package cn.chenxiky.fulfillment.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.fulfillment.domain.event.AllocationFailedEvent;
import cn.chenxiky.fulfillment.domain.event.ShippedEvent;
import cn.chenxiky.fulfillment.domain.model.OutboundLine;
import cn.chenxiky.fulfillment.domain.model.OutboundOrder;
import cn.chenxiky.fulfillment.domain.model.OutboundStatus;
import cn.chenxiky.fulfillment.domain.repository.OutboundRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 出库单仓储实现：主表 + 行项 + outbox 同事务。 */
@Repository
public class OutboundRepositoryImpl implements OutboundRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final OutboundMapper mapper;
    private final OutboundLineMapper lineMapper;
    private final FulfillmentOutboxMapper outboxMapper;

    public OutboundRepositoryImpl(OutboundMapper mapper, OutboundLineMapper lineMapper,
                                  FulfillmentOutboxMapper outboxMapper) {
        this.mapper = mapper;
        this.lineMapper = lineMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public OutboundOrder save(OutboundOrder order) {
        OutboundEntity row = toEntity(order);
        if (mapper.selectById(order.id()) == null) {
            row.setCreatedAt(now());
            mapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            mapper.updateById(row);
        }
        lineMapper.delete(Wrappers.<OutboundLineEntity>lambdaQuery()
                .eq(OutboundLineEntity::getOutboundId, order.id()));
        for (OutboundLine line : order.getLines()) {
            lineMapper.insert(toLineEntity(line));
        }
        for (DomainEvent event : order.pullEvents()) {
            FulfillmentOutboxEntity e = new FulfillmentOutboxEntity();
            e.setEventId(event.eventId());
            e.setAggregateId(order.id());
            e.setPayload(toPayload(event));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return order;
    }

    @Override
    public Optional<OutboundOrder> findById(String outboundId) {
        return Optional.ofNullable(mapper.selectById(outboundId)).map(this::toAggregate);
    }

    @Override
    public Optional<OutboundOrder> findByOrderId(String orderId) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<OutboundEntity>lambdaQuery()
                        .eq(OutboundEntity::getOrderId, orderId)
                        .orderByDesc(OutboundEntity::getCreatedAt)
                        .last("LIMIT 1")))
                .map(this::toAggregate);
    }

    @Override
    public List<OutboundOrder> findPage(int offset, int limit, OutboundStatus status,
                                        String warehouseId, String keyword) {
        return mapper.selectList(Wrappers.<OutboundEntity>lambdaQuery()
                        .eq(status != null, OutboundEntity::getStatus, status == null ? null : status.name())
                        .eq(warehouseId != null && !warehouseId.isBlank(), OutboundEntity::getWarehouseId, warehouseId)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(OutboundEntity::getOutboundNo, keyword)
                                .or().like(OutboundEntity::getScOrderNo, keyword)
                                .or().like(OutboundEntity::getTrackingNo, keyword))
                        .orderByDesc(OutboundEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(OutboundStatus status, String warehouseId, String keyword) {
        return mapper.selectCount(Wrappers.<OutboundEntity>lambdaQuery()
                .eq(status != null, OutboundEntity::getStatus, status == null ? null : status.name())
                .eq(warehouseId != null && !warehouseId.isBlank(), OutboundEntity::getWarehouseId, warehouseId)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(OutboundEntity::getOutboundNo, keyword)
                        .or().like(OutboundEntity::getScOrderNo, keyword)
                        .or().like(OutboundEntity::getTrackingNo, keyword)));
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof ShippedEvent ev) {
                StringBuilder lines = new StringBuilder("[");
                for (int i = 0; i < ev.lines().size(); i++) {
                    OutboundLine l = ev.lines().get(i);
                    if (i > 0) lines.append(",");
                    lines.append(String.format("{\"skuCode\":\"%s\",\"qty\":%d}",
                            l.getSkuCode(), l.getPickedQty() > 0 ? l.getPickedQty() : l.getQty()));
                }
                lines.append("]");
                return String.format(
                        "{\"topic\":\"fulfillment.shipped\",\"outboundNo\":\"%s\",\"orderId\":\"%s\"," +
                                "\"scOrderNo\":\"%s\",\"warehouseId\":\"%s\",\"trackingNo\":\"%s\",\"lines\":%s}",
                        ev.outboundNo(), ev.orderId(), ev.scOrderNo(),
                        ev.warehouseId(), ev.trackingNo(), lines);
            }
            if (event instanceof AllocationFailedEvent ev) {
                return String.format(
                        "{\"topic\":\"fulfillment.allocation-failed\",\"outboundNo\":\"%s\",\"orderId\":\"%s\",\"reason\":\"%s\"}",
                        ev.outboundNo(), ev.orderId(), ev.reason() == null ? "" : ev.reason());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private OutboundEntity toEntity(OutboundOrder o) {
        OutboundEntity e = new OutboundEntity();
        e.setOutboundId(o.getOutboundId());
        e.setOutboundNo(o.getOutboundNo());
        e.setOrderId(o.getOrderId());
        e.setScOrderNo(o.getScOrderNo());
        e.setShopId(o.getShopId());
        e.setPlatform(o.getPlatform());
        e.setWarehouseId(o.getWarehouseId());
        e.setStatus(o.getStatus().name());
        e.setTrackingNo(o.getTrackingNo());
        e.setShippedAt(o.getShippedAt() == null ? null : LocalDateTime.ofInstant(o.getShippedAt(), ZoneOffset.UTC));
        e.setCancelReason(o.getCancelReason());
        e.setRemark(o.getRemark());
        return e;
    }

    private OutboundLineEntity toLineEntity(OutboundLine l) {
        OutboundLineEntity e = new OutboundLineEntity();
        e.setLineId(l.getLineId());
        e.setOutboundId(l.getOutboundId());
        e.setSkuCode(l.getSkuCode());
        e.setQty(l.getQty());
        e.setPickedQty(l.getPickedQty());
        e.setCreatedAt(now());
        return e;
    }

    private OutboundOrder toAggregate(OutboundEntity e) {
        OutboundOrder o = new OutboundOrder(e.getOutboundId(), e.getOutboundNo(), e.getOrderId(),
                e.getScOrderNo(), e.getShopId(), e.getPlatform(), e.getWarehouseId(), null);
        o.loadStatus(OutboundStatus.of(e.getStatus()));
        o.loadTrackingNo(e.getTrackingNo());
        o.loadShippedAt(e.getShippedAt() == null ? null : e.getShippedAt().toInstant(ZoneOffset.UTC));
        o.loadCancelReason(e.getCancelReason());
        o.loadRemark(e.getRemark());
        List<OutboundLine> lines = new ArrayList<>();
        for (OutboundLineEntity le : lineMapper.selectList(Wrappers.<OutboundLineEntity>lambdaQuery()
                .eq(OutboundLineEntity::getOutboundId, e.getOutboundId()))) {
            OutboundLine line = new OutboundLine(le.getLineId(), le.getOutboundId(),
                    le.getSkuCode(), le.getQty());
            if (le.getPickedQty() != null && le.getPickedQty() > 0) {
                line.recordPicked(le.getPickedQty());
            }
            lines.add(line);
        }
        o.loadLines(lines);
        return o;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
