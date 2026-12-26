package cn.chenxiky.inventory.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.inventory.domain.event.StockLowEvent;
import cn.chenxiky.inventory.domain.event.StockChangedEvent;

/**
 * StockItem 库存聚合根：SKU × 仓库 唯一身份，四口径唯一主权。
 *
 * <p>聚合不变式（设计红线，全部在聚合内守卫）：
 * <ul>
 *   <li>四口径量值恒 ≥ 0</li>
 *   <li>OCCUPY/RELEASE/LOCK/UNLOCK 是口径间转移，总量不变</li>
 *   <li>INBOUND/OUTBOUND 改变总量；OUTBOUND 只能从 occupied 扣（先占用后出库）</li>
 *   <li>可用 ≤ 再订货点时发布 StockLowEvent（每口径迁移最多触发一次）</li>
 * </ul>
 */
public class StockItem extends AggregateRoot<String> {

    private final String itemId;
    private final String skuCode;
    private final String warehouseId;
    private int qtyAvailable;
    private int qtyInbound;
    private int qtyOccupied;
    private int qtyLocked;
    private int reorderPoint;
    private String batchNo;
    private StockItemStatus status;
    private String remark;

    public StockItem(String itemId, String skuCode, String warehouseId, int reorderPoint, String remark) {
        if (skuCode == null || skuCode.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (warehouseId == null || warehouseId.isBlank()) throw new IllegalArgumentException("仓库不能为空");
        if (reorderPoint < 0) throw new IllegalArgumentException("再订货点不能为负");
        this.itemId = itemId;
        this.skuCode = skuCode;
        this.warehouseId = warehouseId;
        this.reorderPoint = reorderPoint;
        this.remark = remark;
        this.status = StockItemStatus.ACTIVE;
    }

    @Override
    public String id() { return itemId; }

    /** 仓库是否可用。 */
    private void assertActive() {
        if (status != StockItemStatus.ACTIVE) {
            throw new IllegalStateException("库存 " + itemId + " 状态 " + status + "，禁止口径变更");
        }
    }

    private void assertNonNegative(int v, StockQuota q) {
        if (v < 0) throw new IllegalStateException(
                String.format("%s 口径不能为负（SKU=%s 仓=%s 当前=%d 变动后=%d）",
                        q, skuCode, warehouseId, quotaOf(q), v));
    }

    public int quotaOf(StockQuota q) {
        return switch (q) {
            case AVAILABLE -> qtyAvailable;
            case INBOUND -> qtyInbound;
            case OCCUPIED -> qtyOccupied;
            case LOCKED -> qtyLocked;
        };
    }

    private void setQuota(StockQuota q, int v) {
        assertNonNegative(v, q);
        switch (q) {
            case AVAILABLE -> qtyAvailable = v;
            case INBOUND -> qtyInbound = v;
            case OCCUPIED -> qtyOccupied = v;
            case LOCKED -> qtyLocked = v;
        }
    }

    /**
     * 口径变更统一入口。返回本条流水应记录的带符号变化量说明（口径对）。
     * 幂等由 application 层查 idempotency_key 保证，聚合不管重放。
     */
    public void apply(MovementType type, int qty, String refType, String refId) {
        assertActive();
        if (qty <= 0) throw new IllegalArgumentException("变动数量必须为正：" + qty);
        switch (type) {
            case INBOUND -> {
                setQuota(StockQuota.AVAILABLE, qtyAvailable + qty);
            }
            case INBOUND_ARRIVE -> {
                // 在途转可用：采购收货
                if (qtyInbound < qty) throw new IllegalStateException(
                        "在途量不足：在途=" + qtyInbound + " 要求=" + qty);
                setQuota(StockQuota.INBOUND, qtyInbound - qty);
                setQuota(StockQuota.AVAILABLE, qtyAvailable + qty);
            }
            case OCCUPY -> {
                if (qtyAvailable < qty) throw new IllegalStateException(
                        String.format("可用量不足：可用=%d 要求占用=%d（SKU=%s 仓=%s）",
                                qtyAvailable, qty, skuCode, warehouseId));
                setQuota(StockQuota.AVAILABLE, qtyAvailable - qty);
                setQuota(StockQuota.OCCUPIED, qtyOccupied + qty);
            }
            case RELEASE -> {
                if (qtyOccupied < qty) throw new IllegalStateException(
                        "占用量不足：占用=" + qtyOccupied + " 要求释放=" + qty);
                setQuota(StockQuota.OCCUPIED, qtyOccupied - qty);
                setQuota(StockQuota.AVAILABLE, qtyAvailable + qty);
            }
            case OUTBOUND -> {
                // 出库：占用转出（总量减少）
                if (qtyOccupied < qty) throw new IllegalStateException(
                        "占用量不足，不可出库：占用=" + qtyOccupied + " 出库=" + qty);
                setQuota(StockQuota.OCCUPIED, qtyOccupied - qty);
            }
            case LOCK -> {
                if (qtyAvailable < qty) throw new IllegalStateException(
                        "可用量不足，不可锁定：可用=" + qtyAvailable + " 锁定=" + qty);
                setQuota(StockQuota.AVAILABLE, qtyAvailable - qty);
                setQuota(StockQuota.LOCKED, qtyLocked + qty);
            }
            case UNLOCK -> {
                if (qtyLocked < qty) throw new IllegalStateException(
                        "锁定量不足：锁定=" + qtyLocked + " 要求解锁=" + qty);
                setQuota(StockQuota.LOCKED, qtyLocked - qty);
                setQuota(StockQuota.AVAILABLE, qtyAvailable + qty);
            }
            case ADJUST -> {
                // 账实调整：调用方在 quotaType 指定口径，ref 承载 delta（可正可负）
                throw new IllegalArgumentException("ADJUST 请走 adjustQuota()");
            }
        }
        registerEvent(new StockChangedEvent(DomainEvent.meta(), itemId, skuCode, warehouseId,
                type.name(), qty, refType, refId,
                qtyAvailable, qtyInbound, qtyOccupied, qtyLocked, java.time.Instant.now()));
        // 再订货点检查：可用 ≤ 阈值发低水位事件
        if (qtyAvailable <= reorderPoint) {
            registerEvent(new StockLowEvent(DomainEvent.meta(), itemId, skuCode, warehouseId,
                    qtyAvailable, reorderPoint, java.time.Instant.now()));
        }
    }

    /** 账实调整：直接修正某口径（delta 可正可负，需巡检依据）。 */
    public void adjustQuota(StockQuota quota, int delta, String refType, String refId) {
        assertActive();
        if (delta == 0) throw new IllegalArgumentException("调整量不能为 0");
        setQuota(quota, quotaOf(quota) + delta);
        registerEvent(new StockChangedEvent(DomainEvent.meta(), itemId, skuCode, warehouseId,
                MovementType.ADJUST.name() + ":" + quota, delta, refType, refId,
                qtyAvailable, qtyInbound, qtyOccupied, qtyLocked, java.time.Instant.now()));
    }

    /** 预占在途：采购下单时登记。 */
    public void addInbound(int qty, String poNo) {
        assertActive();
        if (qty <= 0) throw new IllegalArgumentException("在途登记数量必须为正");
        setQuota(StockQuota.INBOUND, qtyInbound + qty);
        registerEvent(new StockChangedEvent(DomainEvent.meta(), itemId, skuCode, warehouseId,
                MovementType.INBOUND.name() + ":INBOUND_ONLY", qty, "PO", poNo,
                qtyAvailable, qtyInbound, qtyOccupied, qtyLocked, java.time.Instant.now()));
    }

    public void freeze() {
        this.status = StockItemStatus.FROZEN;
    }

    public void unfreeze() {
        if (status != StockItemStatus.FROZEN) throw new IllegalStateException("非冻结态不可解冻");
        this.status = StockItemStatus.ACTIVE;
    }

    public void setReorderPoint(int reorderPoint) {
        if (reorderPoint < 0) throw new IllegalArgumentException("再订货点不能为负");
        this.reorderPoint = reorderPoint;
    }

    // ===== getters =====
    public String getItemId() { return itemId; }
    public String getSkuCode() { return skuCode; }
    public String getWarehouseId() { return warehouseId; }
    public int getQtyAvailable() { return qtyAvailable; }
    public int getQtyInbound() { return qtyInbound; }
    public int getQtyOccupied() { return qtyOccupied; }
    public int getQtyLocked() { return qtyLocked; }
    public int getReorderPoint() { return reorderPoint; }
    public String getBatchNo() { return batchNo; }
    public StockItemStatus getStatus() { return status; }
    public String getRemark() { return remark; }

    // ===== 仓储重建 =====
    public void loadQuotas(int available, int inbound, int occupied, int locked) {
        this.qtyAvailable = available;
        this.qtyInbound = inbound;
        this.qtyOccupied = occupied;
        this.qtyLocked = locked;
    }
    public void loadStatus(StockItemStatus s) { this.status = s; }
    public void loadBatchNo(String b) { this.batchNo = b; }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
}
