package cn.chenxiky.logistics.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.logistics.domain.model.Shipment;
import cn.chenxiky.logistics.domain.model.ShipmentStatus;
import cn.chenxiky.logistics.domain.model.TrackNodeStatus;
import cn.chenxiky.logistics.domain.repository.ShipmentRepository;
import cn.chenxiky.logistics.infrastructure.persistence.ShipmentRepositoryImpl;
import cn.chenxiky.logistics.infrastructure.persistence.TrackingEventEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 物流应用服务：接单（消费已出库）→ 面单 → 轨迹 → 签收；运费三段。
 * 承运商轨迹回调（track）幂等：同 trackingNo + nodeStatus + occurredAt 去重。
 */
@Service
public class LogisticsApplicationService {

    private final ShipmentRepository repository;
    private final ShipmentRepositoryImpl repoImpl;

    public LogisticsApplicationService(ShipmentRepository repository, ShipmentRepositoryImpl repoImpl) {
        this.repository = repository;
        this.repoImpl = repoImpl;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status,
                                    String carrierCode, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        ShipmentStatus st = status == null || status.isBlank() ? null : ShipmentStatus.of(status);
        List<Shipment> rows = repository.findPage((num - 1) * size, size, st, carrierCode, keyword);
        long total = repository.count(st, carrierCode, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public Shipment get(String shipmentId) {
        return repository.findById(shipmentId)
                .orElseThrow(() -> new BizException(404, "运单不存在：" + shipmentId));
    }

    public Shipment getByTrackingNo(String trackingNo) {
        return repository.findByTrackingNo(trackingNo)
                .orElseThrow(() -> new BizException(404, "运单不存在（trackingNo）：" + trackingNo));
    }

    /** 轨迹时间线。 */
    public List<Map<String, Object>> timeline(String trackingNo) {
        return repoImpl.findTrackingTimeline(trackingNo).stream()
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<String, Object>();
                    m.put("nodeStatus", t.getNodeStatus());
                    m.put("nodeDesc", t.getNodeDesc());
                    m.put("location", t.getLocation());
                    m.put("occurredAt", t.getOccurredAt());
                    return m;
                }).toList();
    }

    // ===== 接单（履约域 ShippedEvent 消费入口）=====

    /**
     * 消费已出库事件建运单：trackingNo 衔接，同 outboundNo 幂等。
     */
    @Transactional
    public Shipment createFromShipped(String outboundNo, String trackingNo, String scOrderNo,
                                      String warehouseId, String destinationCountry,
                                      String carrierCode, String shipMode, String remark) {
        if (repository.findByOutboundNo(outboundNo).isPresent()) {
            throw new BizException(409, "该出库单已建运单（幂等）：" + outboundNo);
        }
        if (repository.findByTrackingNo(trackingNo).isPresent()) {
            throw new BizException(409, "trackingNo 已存在：" + trackingNo);
        }
        String shipmentId = "shp-" + UUID.randomUUID();
        Shipment shipment = new Shipment(shipmentId, nextShipmentNo(), outboundNo, trackingNo,
                scOrderNo, warehouseId, destinationCountry, carrierCode, shipMode, remark);
        return repository.save(shipment);
    }

    /** 出面单（labelUrl 必填——真实场景调承运商 API 取面单）。 */
    @Transactional
    public Shipment label(String shipmentId, String labelUrl) {
        Shipment s = get(shipmentId);
        try {
            s.label(labelUrl);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(s);
    }

    /**
     * 轨迹上报（承运商回调）：轨迹节点 append-only + 运单状态推进。
     * 简化幂等：同节点重复上报按时间序追加（真实场景按承运商事件 ID 去重）。
     */
    @Transactional
    public Shipment track(String trackingNo, String nodeStatus, String nodeDesc,
                          String location, String occurredAtIso) {
        Shipment s = getByTrackingNo(trackingNo);
        TrackNodeStatus node = TrackNodeStatus.of(nodeStatus);
        java.time.Instant occurredAt = occurredAtIso == null ? java.time.Instant.now()
                : java.time.Instant.parse(occurredAtIso);
        try {
            s.track(node, nodeDesc, location, occurredAt);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        repoImpl.insertTrackingEvent(trackingNo, node.name(), nodeDesc, location,
                LocalDateTime.ofInstant(occurredAt, ZoneOffset.UTC));
        return repository.save(s);
    }

    /** 手工标异常（停滞/丢失/清关扣关/退回）。 */
    @Transactional
    public Shipment markException(String shipmentId, String code, String desc) {
        Shipment s = get(shipmentId);
        try {
            s.markException(code, desc);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(s);
    }

    // ===== 运费三段 =====

    @Transactional
    public Shipment setEstimatedFee(String shipmentId, BigDecimal amount) {
        Shipment s = get(shipmentId);
        try {
            s.setEstimatedFee(amount);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(s);
    }

    @Transactional
    public Shipment setActualFee(String shipmentId, BigDecimal amount) {
        Shipment s = get(shipmentId);
        try {
            s.setActualFee(amount);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(s);
    }

    /** 对账：差异自动计算并发 FeeReconciledEvent → 财务域。 */
    @Transactional
    public Shipment reconcile(String shipmentId, BigDecimal reconciledAmount, String source) {
        Shipment s = get(shipmentId);
        try {
            s.reconcile(reconciledAmount, source);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(s);
    }

    private String nextShipmentNo() {
        return "SHP" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%06d", Math.abs(System.nanoTime() % 1_000_000));
    }

    public Map<String, Object> toView(Shipment s) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("shipmentId", s.getShipmentId());
        v.put("shipmentNo", s.getShipmentNo());
        v.put("outboundNo", s.getOutboundNo());
        v.put("trackingNo", s.getTrackingNo());
        v.put("scOrderNo", s.getScOrderNo());
        v.put("warehouseId", s.getWarehouseId());
        v.put("destinationCountry", s.getDestinationCountry());
        v.put("carrierCode", s.getCarrierCode());
        v.put("shipMode", s.getShipMode());
        v.put("status", s.getStatus().name());
        v.put("labelUrl", s.getLabelUrl());
        v.put("lastTrackStatus", s.getLastTrackStatus());
        v.put("lastTrackDesc", s.getLastTrackDesc());
        v.put("exceptionCode", s.getExceptionCode());
        v.put("exceptionDesc", s.getExceptionDesc());
        v.put("remark", s.getRemark());
        v.put("fees", s.feeView());
        return v;
    }
}
