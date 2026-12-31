package cn.chenxiky.logistics.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.logistics.domain.event.FeeReconciledEvent;
import cn.chenxiky.logistics.domain.event.TrackingExceptionEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shipment 运单聚合根：物流域主权（已出库→选商→面单→运输→清关→签收）。
 *
 * <p>聚合不变式：
 * <ul>
 *   <li>trackingNo 建单即定且不可变（与履约域衔接键——D8 状态卡单解法）</li>
 *   <li>状态机：CREATED→LABELED→IN_TRANSIT→DELIVERED；EXCEPTION 旁路可恢复回 IN_TRANSIT</li>
 *   <li>面单必须先出（LABELED）才能上网（IN_TRANSIT）</li>
 *   <li>运费三段独立口径：ESTIMATED → ACTUAL → RECONCILED（对账时算差异并发事件）</li>
 *   <li>轨迹 DELIVERED → 运单终态；轨迹 EXCEPTION → 运单进异常旁路并发事件</li>
 * </ul>
 */
public class Shipment extends AggregateRoot<String> {

    private final String shipmentId;
    private final String shipmentNo;
    private final String outboundNo;       // 履约出库单号
    private final String trackingNo;       // 衔接键
    private final String scOrderNo;
    private final String warehouseId;
    private final String destinationCountry;
    private String carrierCode;
    private String shipMode;
    private ShipmentStatus status;
    private String labelUrl;
    private Instant labeledAt;
    private String lastTrackStatus;
    private String lastTrackDesc;
    private Instant lastTrackAt;
    private Instant deliveredAt;
    private String exceptionCode;
    private String exceptionDesc;
    private Instant exceptionAt;
    private String remark;
    // 运费三段（内存态，仓储重建）
    private BigDecimal estimatedFee;
    private BigDecimal actualFee;
    private BigDecimal reconciledFee;

    public Shipment(String shipmentId, String shipmentNo, String outboundNo, String trackingNo,
                    String scOrderNo, String warehouseId, String destinationCountry,
                    String carrierCode, String shipMode, String remark) {
        if (outboundNo == null || outboundNo.isBlank()) throw new IllegalArgumentException("出库单号不能为空");
        if (trackingNo == null || trackingNo.isBlank()) throw new IllegalArgumentException("trackingNo 不能为空");
        if (carrierCode == null || carrierCode.isBlank()) throw new IllegalArgumentException("物流商不能为空");
        this.shipmentId = shipmentId;
        this.shipmentNo = shipmentNo;
        this.outboundNo = outboundNo;
        this.trackingNo = trackingNo;
        this.scOrderNo = scOrderNo;
        this.warehouseId = warehouseId;
        this.destinationCountry = destinationCountry;
        this.carrierCode = carrierCode;
        this.shipMode = shipMode == null || shipMode.isBlank() ? "STANDARD" : shipMode;
        this.remark = remark;
        this.status = ShipmentStatus.CREATED;
    }

    @Override
    public String id() { return shipmentId; }

    /** 出面单（labelUrl 必填）。 */
    public void label(String labelUrl) {
        if (status != ShipmentStatus.CREATED) throw notAllowed("出面单", ShipmentStatus.CREATED);
        if (labelUrl == null || labelUrl.isBlank()) {
            throw new IllegalArgumentException("labelUrl 必填");
        }
        this.labelUrl = labelUrl;
        this.labeledAt = Instant.now();
        this.status = ShipmentStatus.LABELED;
    }

    /**
     * 轨迹上报（承运商回调）：按节点推进运单状态。
     * DELIVERED → 终态；EXCEPTION → 旁路 + 发事件。
     */
    public void track(TrackNodeStatus node, String desc, String location, Instant occurredAt) {
        if (status == ShipmentStatus.CREATED) {
            throw notAllowed("轨迹上报", ShipmentStatus.LABELED);
        }
        if (status.isTerminal()) {
            throw new IllegalStateException("运单已签收，拒绝后续轨迹：" + node);
        }
        this.lastTrackStatus = node.name();
        this.lastTrackDesc = desc;
        this.lastTrackAt = occurredAt;
        switch (node) {
            case PICKED_UP, IN_TRANSIT, CUSTOMS, OUT_FOR_DELIVERY -> {
                // 恢复：异常旁路回主干
                this.status = ShipmentStatus.IN_TRANSIT;
                clearException();
            }
            case DELIVERED -> {
                this.status = ShipmentStatus.DELIVERED;
                this.deliveredAt = occurredAt;
            }
            case EXCEPTION -> {
                this.status = ShipmentStatus.EXCEPTION;
                this.exceptionCode = "TRACK";
                this.exceptionDesc = desc;
                this.exceptionAt = Instant.now();
                registerEvent(new TrackingExceptionEvent(DomainEvent.meta(), shipmentId, shipmentNo,
                        trackingNo, exceptionCode, desc, outboundNo, Instant.now()));
            }
        }
    }

    /** 手工标记异常（停滞/丢失/清关扣关/退回）。 */
    public void markException(String code, String desc) {
        if (status.isTerminal()) throw new IllegalStateException("已签收运单不可标异常");
        this.status = ShipmentStatus.EXCEPTION;
        this.exceptionCode = code;
        this.exceptionDesc = desc;
        this.exceptionAt = Instant.now();
        registerEvent(new TrackingExceptionEvent(DomainEvent.meta(), shipmentId, shipmentNo,
                trackingNo, code, desc, outboundNo, Instant.now()));
    }

    private void clearException() {
        this.exceptionCode = null;
        this.exceptionDesc = null;
        this.exceptionAt = null;
    }

    // ===== 运费三段 =====

    public void setEstimatedFee(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) throw new IllegalArgumentException("预估运费非法");
        if (status != ShipmentStatus.CREATED && status != ShipmentStatus.LABELED) {
            throw notAllowed("录预估运费", ShipmentStatus.CREATED);
        }
        this.estimatedFee = amount;
    }

    public void setActualFee(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) throw new IllegalArgumentException("实际运费非法");
        if (status == ShipmentStatus.CREATED) {
            throw notAllowed("录实际运费", ShipmentStatus.LABELED);
        }
        this.actualFee = amount;
    }

    /** 对账：算差异并发 FeeReconciledEvent。 */
    public void reconcile(BigDecimal reconciledAmount, String source) {
        if (reconciledAmount == null || reconciledAmount.signum() < 0) {
            throw new IllegalArgumentException("对账金额非法");
        }
        if (actualFee == null) {
            throw new IllegalStateException("无实际运费不可对账（先录 ACTUAL 段）");
        }
        this.reconciledFee = reconciledAmount;
        BigDecimal diff = reconciledAmount.subtract(actualFee);
        registerEvent(new FeeReconciledEvent(DomainEvent.meta(), shipmentId, shipmentNo,
                trackingNo, actualFee, reconciledFee, diff, "USD", Instant.now()));
    }

    private IllegalStateException notAllowed(String action, ShipmentStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    // ===== getters =====
    public String getShipmentId() { return shipmentId; }
    public String getShipmentNo() { return shipmentNo; }
    public String getOutboundNo() { return outboundNo; }
    public String getTrackingNo() { return trackingNo; }
    public String getScOrderNo() { return scOrderNo; }
    public String getWarehouseId() { return warehouseId; }
    public String getDestinationCountry() { return destinationCountry; }
    public String getCarrierCode() { return carrierCode; }
    public String getShipMode() { return shipMode; }
    public ShipmentStatus getStatus() { return status; }
    public String getLabelUrl() { return labelUrl; }
    public Instant getLabeledAt() { return labeledAt; }
    public String getLastTrackStatus() { return lastTrackStatus; }
    public String getLastTrackDesc() { return lastTrackDesc; }
    public Instant getLastTrackAt() { return lastTrackAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public String getExceptionCode() { return exceptionCode; }
    public String getExceptionDesc() { return exceptionDesc; }
    public Instant getExceptionAt() { return exceptionAt; }
    public String getRemark() { return remark; }
    public BigDecimal getEstimatedFee() { return estimatedFee; }
    public BigDecimal getActualFee() { return actualFee; }
    public BigDecimal getReconciledFee() { return reconciledFee; }

    // ===== 仓储重建 =====
    public void loadStatus(ShipmentStatus s) { this.status = s; }
    public void loadLabel(String url, Instant at) { this.labelUrl = url; this.labeledAt = at; }
    public void loadLastTrack(String st, String desc, Instant at) {
        this.lastTrackStatus = st; this.lastTrackDesc = desc; this.lastTrackAt = at;
    }
    public void loadDeliveredAt(Instant t) { this.deliveredAt = t; }
    public void loadException(String code, String desc, Instant at) {
        this.exceptionCode = code; this.exceptionDesc = desc; this.exceptionAt = at;
    }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
    public void loadFees(BigDecimal est, BigDecimal act, BigDecimal rec) {
        this.estimatedFee = est; this.actualFee = act; this.reconciledFee = rec;
    }

    /** 费用视图。 */
    public Map<String, Object> feeView() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("estimated", estimatedFee);
        m.put("actual", actualFee);
        m.put("reconciled", reconciledFee);
        m.put("diff", reconciledFee == null || actualFee == null ? null
                : reconciledFee.subtract(actualFee));
        return m;
    }
}
