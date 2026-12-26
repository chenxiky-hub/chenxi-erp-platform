package cn.chenxiky.fulfillment.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.fulfillment.domain.event.ShippedEvent;
import cn.chenxiky.fulfillment.domain.event.AllocationFailedEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 出库单聚合根：履约域主权（方案：订单已创建→占用库存→生成出库单→拣货→标发→出库）。
 *
 * <p>聚合不变式：
 * <ul>
 *   <li>至少一行行项；每行 skuCode + qty 对应库存域一次占用</li>
 *   <li>SHIPPED 必须带 trackingNo（与物流域衔接键——D8 状态卡单的解法）</li>
 *   <li>SHIPPED/CANCELLED 终态；CANCELLED 必须释放已占用库存</li>
 *   <li>占用失败（库存不足）发布 AllocationFailedEvent → 上游人工介入</li>
 * </ul>
 */
public class OutboundOrder extends AggregateRoot<String> {

    private final String outboundId;
    private final String outboundNo;
    private final String orderId;
    private final String scOrderNo;
    private final String shopId;
    private final String platform;
    private final String warehouseId;
    private OutboundStatus status;
    private String trackingNo;
    private Instant shippedAt;
    private String cancelReason;
    private String remark;
    private final List<OutboundLine> lines = new ArrayList<>();

    public OutboundOrder(String outboundId, String outboundNo, String orderId, String scOrderNo,
                         String shopId, String platform, String warehouseId, String remark) {
        if (orderId == null || orderId.isBlank()) throw new IllegalArgumentException("订单 ID 不能为空");
        if (scOrderNo == null || scOrderNo.isBlank()) throw new IllegalArgumentException("scOrderNo 不能为空");
        if (warehouseId == null || warehouseId.isBlank()) throw new IllegalArgumentException("仓库不能为空");
        this.outboundId = outboundId;
        this.outboundNo = outboundNo;
        this.orderId = orderId;
        this.scOrderNo = scOrderNo;
        this.shopId = shopId;
        this.platform = platform;
        this.warehouseId = warehouseId;
        this.remark = remark;
        this.status = OutboundStatus.CREATED;
    }

    @Override
    public String id() { return outboundId; }

    public void addLine(OutboundLine line) {
        if (status != OutboundStatus.CREATED) {
            throw new IllegalStateException("状态 " + status + " 不可加行项");
        }
        lines.add(line);
    }

    /** 库存占用成功 → ALLOCATED。 */
    public void markAllocated() {
        if (status != OutboundStatus.CREATED) throw notAllowed("占用", OutboundStatus.CREATED);
        this.status = OutboundStatus.ALLOCATED;
    }

    /** 库存占用失败（任一行不足）→ 记录并留在 CREATED 等人工处理。 */
    public void markAllocationFailed(String reason) {
        if (status != OutboundStatus.CREATED) throw notAllowed("占用失败标记", OutboundStatus.CREATED);
        this.remark = (remark == null ? "" : remark) + " [占用失败：" + reason + "]";
        registerEvent(new AllocationFailedEvent(DomainEvent.meta(), outboundId, outboundNo,
                orderId, scOrderNo, reason, Instant.now()));
    }

    /** 开始拣货。 */
    public void startPicking() {
        if (status != OutboundStatus.ALLOCATED) throw notAllowed("拣货", OutboundStatus.ALLOCATED);
        this.status = OutboundStatus.PICKING;
    }

    /** 拣货完成（逐行回填实拣数量）。 */
    public void pick(String lineId, int pickedQty) {
        if (status != OutboundStatus.PICKING) throw notAllowed("拣货回填", OutboundStatus.PICKING);
        for (OutboundLine line : lines) {
            if (line.getLineId().equals(lineId)) {
                line.recordPicked(pickedQty);
                return;
            }
        }
        throw new IllegalArgumentException("行项不存在：" + lineId);
    }

    /** 全部行拣完 → PICKED。 */
    public void completePicking() {
        if (status != OutboundStatus.PICKING) throw notAllowed("拣货完成", OutboundStatus.PICKING);
        for (OutboundLine line : lines) {
            if (!line.isPicked()) {
                throw new IllegalStateException("行 " + line.getSkuCode() + " 未回填实拣数量");
            }
        }
        this.status = OutboundStatus.PICKED;
    }

    /** 标发出库：必须带 trackingNo（物流域衔接键），发布 ShippedEvent。 */
    public void ship(String trackingNo) {
        if (status != OutboundStatus.PICKED) throw notAllowed("标发", OutboundStatus.PICKED);
        if (trackingNo == null || trackingNo.isBlank()) {
            throw new IllegalArgumentException("trackingNo 必填（物流域衔接键）");
        }
        this.trackingNo = trackingNo;
        this.status = OutboundStatus.SHIPPED;
        this.shippedAt = Instant.now();
        registerEvent(new ShippedEvent(DomainEvent.meta(), outboundId, outboundNo,
                orderId, scOrderNo, shopId, platform, warehouseId, trackingNo,
                snapshotLines(), shippedAt));
    }

    /** 取消（SHIPPED 前均可）：需释放已占用库存（应用层编排）。 */
    public void cancel(String reason) {
        if (status.isTerminal()) throw notAllowed("取消", status);
        if (status == OutboundStatus.CREATED) {
            throw new IllegalStateException("CREATED 态未占用库存，直接删除即可，不走取消");
        }
        this.status = OutboundStatus.CANCELLED;
        this.cancelReason = reason;
    }

    /** 是否已占用库存（取消时需释放）。 */
    public boolean hasAllocation() {
        return status == OutboundStatus.ALLOCATED || status == OutboundStatus.PICKING
                || status == OutboundStatus.PICKED;
    }

    private IllegalStateException notAllowed(String action, OutboundStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    private List<OutboundLine> snapshotLines() { return List.copyOf(lines); }

    // ===== getters =====
    public String getOutboundId() { return outboundId; }
    public String getOutboundNo() { return outboundNo; }
    public String getOrderId() { return orderId; }
    public String getScOrderNo() { return scOrderNo; }
    public String getShopId() { return shopId; }
    public String getPlatform() { return platform; }
    public String getWarehouseId() { return warehouseId; }
    public OutboundStatus getStatus() { return status; }
    public String getTrackingNo() { return trackingNo; }
    public Instant getShippedAt() { return shippedAt; }
    public String getCancelReason() { return cancelReason; }
    public String getRemark() { return remark; }
    public List<OutboundLine> getLines() { return List.copyOf(lines); }

    // ===== 仓储重建 =====
    public void loadStatus(OutboundStatus s) { this.status = s; }
    public void loadLines(List<OutboundLine> loaded) {
        this.lines.clear();
        if (loaded != null) this.lines.addAll(loaded);
    }
    public void loadTrackingNo(String t) { this.trackingNo = t; }
    public void loadShippedAt(Instant t) { this.shippedAt = t; }
    public void loadCancelReason(String r) { this.cancelReason = r; }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
}
