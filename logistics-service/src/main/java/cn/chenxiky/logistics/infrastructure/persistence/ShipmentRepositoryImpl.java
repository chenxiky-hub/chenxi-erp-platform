package cn.chenxiky.logistics.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.logistics.domain.event.FeeReconciledEvent;
import cn.chenxiky.logistics.domain.event.TrackingExceptionEvent;
import cn.chenxiky.logistics.domain.model.Shipment;
import cn.chenxiky.logistics.domain.model.ShipmentStatus;
import cn.chenxiky.logistics.domain.repository.ShipmentRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 运单仓储实现：主表 + 轨迹 append-only + 费用三段 + outbox 同事务。 */
@Repository
public class ShipmentRepositoryImpl implements ShipmentRepository {

    private final ShipmentMapper shipmentMapper;
    private final TrackingEventMapper trackingMapper;
    private final ShipmentFeeMapper feeMapper;
    private final LogisticsOutboxMapper outboxMapper;

    public ShipmentRepositoryImpl(ShipmentMapper shipmentMapper, TrackingEventMapper trackingMapper,
                                  ShipmentFeeMapper feeMapper, LogisticsOutboxMapper outboxMapper) {
        this.shipmentMapper = shipmentMapper;
        this.trackingMapper = trackingMapper;
        this.feeMapper = feeMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public Shipment save(Shipment shipment) {
        ShipmentEntity row = toEntity(shipment);
        if (shipmentMapper.selectById(shipment.id()) == null) {
            row.setCreatedAt(now());
            shipmentMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            shipmentMapper.updateById(row);
        }
        // 费用三段 upsert
        upsertFee(shipment.getShipmentNo(), "ESTIMATED", shipment.getEstimatedFee(), null, null);
        upsertFee(shipment.getShipmentNo(), "ACTUAL", shipment.getActualFee(), null, null);
        upsertFee(shipment.getShipmentNo(), "RECONCILED", shipment.getReconciledFee(),
                shipment.getReconciledFee() == null || shipment.getActualFee() == null ? null
                        : shipment.getReconciledFee().subtract(shipment.getActualFee()),
                "reconcile");
        // 事件 outbox
        for (DomainEvent event : shipment.pullEvents()) {
            LogisticsOutboxEntity e = new LogisticsOutboxEntity();
            e.setEventId(event.eventId());
            e.setAggregateId(shipment.id());
            e.setPayload(toPayload(event));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return shipment;
    }

    private void upsertFee(String shipmentNo, String feeType, BigDecimal amount,
                           BigDecimal diff, String source) {
        if (amount == null) return;
        ShipmentFeeEntity existing = feeMapper.selectOne(Wrappers.<ShipmentFeeEntity>lambdaQuery()
                .eq(ShipmentFeeEntity::getShipmentNo, shipmentNo)
                .eq(ShipmentFeeEntity::getFeeType, feeType));
        if (existing == null) {
            ShipmentFeeEntity f = new ShipmentFeeEntity();
            f.setFeeId("fee-" + UUID.randomUUID());
            f.setShipmentNo(shipmentNo);
            f.setFeeType(feeType);
            f.setAmount(amount);
            f.setCurrency("USD");
            f.setDiffAmount(diff);
            f.setSource(source);
            f.setCreatedAt(now());
            feeMapper.insert(f);
        } else {
            existing.setAmount(amount);
            existing.setDiffAmount(diff);
            feeMapper.updateById(existing);
        }
    }

    @Override
    public Optional<Shipment> findById(String shipmentId) {
        return Optional.ofNullable(shipmentMapper.selectById(shipmentId)).map(this::toAggregate);
    }

    @Override
    public Optional<Shipment> findByTrackingNo(String trackingNo) {
        return Optional.ofNullable(shipmentMapper.selectOne(Wrappers.<ShipmentEntity>lambdaQuery()
                        .eq(ShipmentEntity::getTrackingNo, trackingNo)))
                .map(this::toAggregate);
    }

    @Override
    public Optional<Shipment> findByOutboundNo(String outboundNo) {
        return Optional.ofNullable(shipmentMapper.selectOne(Wrappers.<ShipmentEntity>lambdaQuery()
                        .eq(ShipmentEntity::getOutboundNo, outboundNo)
                        .orderByDesc(ShipmentEntity::getCreatedAt)
                        .last("LIMIT 1")))
                .map(this::toAggregate);
    }

    @Override
    public List<Shipment> findPage(int offset, int limit, ShipmentStatus status,
                                   String carrierCode, String keyword) {
        return shipmentMapper.selectList(Wrappers.<ShipmentEntity>lambdaQuery()
                        .eq(status != null, ShipmentEntity::getStatus, status == null ? null : status.name())
                        .eq(carrierCode != null && !carrierCode.isBlank(), ShipmentEntity::getCarrierCode, carrierCode)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(ShipmentEntity::getShipmentNo, keyword)
                                .or().like(ShipmentEntity::getTrackingNo, keyword)
                                .or().like(ShipmentEntity::getOutboundNo, keyword))
                        .orderByDesc(ShipmentEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(ShipmentStatus status, String carrierCode, String keyword) {
        return shipmentMapper.selectCount(Wrappers.<ShipmentEntity>lambdaQuery()
                .eq(status != null, ShipmentEntity::getStatus, status == null ? null : status.name())
                .eq(carrierCode != null && !carrierCode.isBlank(), ShipmentEntity::getCarrierCode, carrierCode)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ShipmentEntity::getShipmentNo, keyword)
                        .or().like(ShipmentEntity::getTrackingNo, keyword)
                        .or().like(ShipmentEntity::getOutboundNo, keyword)));
    }

    /** 轨迹节点落库（append-only，application 层同事务调用）。 */
    @Transactional
    public void insertTrackingEvent(String trackingNo, String nodeStatus, String nodeDesc,
                                    String location, LocalDateTime occurredAt) {
        TrackingEventEntity t = new TrackingEventEntity();
        t.setEventId("te-" + UUID.randomUUID());
        t.setTrackingNo(trackingNo);
        t.setNodeStatus(nodeStatus);
        t.setNodeDesc(nodeDesc);
        t.setLocation(location);
        t.setOccurredAt(occurredAt);
        t.setCreatedAt(now());
        trackingMapper.insert(t);
    }

    /** 查轨迹时间线。 */
    public List<TrackingEventEntity> findTrackingTimeline(String trackingNo) {
        return trackingMapper.selectList(Wrappers.<TrackingEventEntity>lambdaQuery()
                .eq(TrackingEventEntity::getTrackingNo, trackingNo)
                .orderByAsc(TrackingEventEntity::getOccurredAt));
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof TrackingExceptionEvent ev) {
                return String.format(
                        "{\"topic\":\"logistics.tracking-exception\",\"shipmentNo\":\"%s\",\"trackingNo\":\"%s\"," +
                                "\"outboundNo\":\"%s\",\"exceptionCode\":\"%s\",\"exceptionDesc\":\"%s\"}",
                        ev.shipmentNo(), ev.trackingNo(), ev.outboundNo(),
                        ev.exceptionCode(), ev.exceptionDesc() == null ? "" : ev.exceptionDesc());
            }
            if (event instanceof FeeReconciledEvent ev) {
                return String.format(
                        "{\"topic\":\"logistics.fee-reconciled\",\"shipmentNo\":\"%s\",\"trackingNo\":\"%s\"," +
                                "\"actualAmount\":%s,\"reconciledAmount\":%s,\"diff\":%s,\"currency\":\"%s\"}",
                        ev.shipmentNo(), ev.trackingNo(), ev.actualAmount().toPlainString(),
                        ev.reconciledAmount().toPlainString(), ev.diff().toPlainString(), ev.currency());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private ShipmentEntity toEntity(Shipment s) {
        ShipmentEntity e = new ShipmentEntity();
        e.setShipmentId(s.getShipmentId());
        e.setShipmentNo(s.getShipmentNo());
        e.setOutboundNo(s.getOutboundNo());
        e.setTrackingNo(s.getTrackingNo());
        e.setScOrderNo(s.getScOrderNo());
        e.setWarehouseId(s.getWarehouseId());
        e.setDestinationCountry(s.getDestinationCountry());
        e.setCarrierCode(s.getCarrierCode());
        e.setShipMode(s.getShipMode());
        e.setStatus(s.getStatus().name());
        e.setLabelUrl(s.getLabelUrl());
        e.setLabeledAt(toLdt(s.getLabeledAt()));
        e.setLastTrackStatus(s.getLastTrackStatus());
        e.setLastTrackDesc(s.getLastTrackDesc());
        e.setLastTrackAt(toLdt(s.getLastTrackAt()));
        e.setDeliveredAt(toLdt(s.getDeliveredAt()));
        e.setExceptionCode(s.getExceptionCode());
        e.setExceptionDesc(s.getExceptionDesc());
        e.setExceptionAt(toLdt(s.getExceptionAt()));
        e.setRemark(s.getRemark());
        return e;
    }

    private Shipment toAggregate(ShipmentEntity e) {
        Shipment s = new Shipment(e.getShipmentId(), e.getShipmentNo(), e.getOutboundNo(),
                e.getTrackingNo(), e.getScOrderNo(), e.getWarehouseId(), e.getDestinationCountry(),
                e.getCarrierCode(), e.getShipMode(), null);
        s.loadStatus(ShipmentStatus.of(e.getStatus()));
        s.loadLabel(e.getLabelUrl(), toInstant(e.getLabeledAt()));
        s.loadLastTrack(e.getLastTrackStatus(), e.getLastTrackDesc(), toInstant(e.getLastTrackAt()));
        s.loadDeliveredAt(toInstant(e.getDeliveredAt()));
        s.loadException(e.getExceptionCode(), e.getExceptionDesc(), toInstant(e.getExceptionAt()));
        s.loadRemark(e.getRemark());
        // 费用三段重建
        BigDecimal est = null, act = null, rec = null;
        for (ShipmentFeeEntity f : feeMapper.selectList(Wrappers.<ShipmentFeeEntity>lambdaQuery()
                .eq(ShipmentFeeEntity::getShipmentNo, e.getShipmentNo()))) {
            switch (f.getFeeType()) {
                case "ESTIMATED" -> est = f.getAmount();
                case "ACTUAL" -> act = f.getAmount();
                case "RECONCILED" -> rec = f.getAmount();
            }
        }
        s.loadFees(est, act, rec);
        return s;
    }

    private static LocalDateTime toLdt(java.time.Instant t) {
        return t == null ? null : LocalDateTime.ofInstant(t, ZoneOffset.UTC);
    }

    private static java.time.Instant toInstant(LocalDateTime t) {
        return t == null ? null : t.toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
