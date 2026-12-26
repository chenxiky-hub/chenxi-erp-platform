package cn.chenxiky.inventory;

import cn.chenxiky.inventory.domain.model.MovementType;
import cn.chenxiky.inventory.domain.model.StockItem;
import cn.chenxiky.inventory.domain.model.StockQuota;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 库存聚合不变式测试：四口径状态机 + 乐观守卫 + 事件。
 */
class StockItemTest {

    private StockItem newItem() {
        StockItem i = new StockItem("stk-1", "SKU-A", "wh-01", 10, null);
        i.loadQuotas(0, 0, 0, 0);
        return i;
    }

    @Test
    void inbound_then_occupy_then_outbound() {
        StockItem i = newItem();

        i.apply(MovementType.INBOUND, 100, "PO", "PO-1");
        assertEquals(100, i.getQtyAvailable());

        i.apply(MovementType.OCCUPY, 30, "ORDER", "SO-1");
        assertEquals(70, i.getQtyAvailable());
        assertEquals(30, i.getQtyOccupied());

        i.apply(MovementType.OUTBOUND, 30, "ORDER", "SO-1");
        assertEquals(70, i.getQtyAvailable());
        assertEquals(0, i.getQtyOccupied(), "出库后占用清零，总量减少");
    }

    @Test
    void occupy_insufficientAvailable_rejected() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 10, "PO", "PO-1");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> i.apply(MovementType.OCCUPY, 11, "ORDER", "SO-1"));
        assertTrue(e.getMessage().contains("可用量不足"));
    }

    @Test
    void outbound_requiresOccupied_notAvailable() {
        // 设计红线：出库只能从占用扣，不能从可用直接扣
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 50, "PO", "PO-1");
        assertThrows(IllegalStateException.class,
                () -> i.apply(MovementType.OUTBOUND, 10, "ORDER", "SO-1"),
                "未占用直接出库必须被拒");
    }

    @Test
    void lock_unlock_roundTrip() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 50, "PO", "PO-1");

        i.apply(MovementType.LOCK, 20, "QC", "QC-1");
        assertEquals(30, i.getQtyAvailable());
        assertEquals(20, i.getQtyLocked());

        i.apply(MovementType.UNLOCK, 20, "QC", "QC-1");
        assertEquals(50, i.getQtyAvailable());
        assertEquals(0, i.getQtyLocked());
    }

    @Test
    void inboundArrive_transfersInboundToAvailable() {
        StockItem i = newItem();
        i.addInbound(80, "PO-2");
        assertEquals(80, i.getQtyInbound());
        assertEquals(0, i.getQtyAvailable());

        i.apply(MovementType.INBOUND_ARRIVE, 80, "PO", "PO-2");
        assertEquals(0, i.getQtyInbound());
        assertEquals(80, i.getQtyAvailable());
    }

    @Test
    void inboundArrive_exceedsInbound_rejected() {
        StockItem i = newItem();
        i.addInbound(50, "PO-3");
        assertThrows(IllegalStateException.class,
                () -> i.apply(MovementType.INBOUND_ARRIVE, 60, "PO", "PO-3"));
    }

    @Test
    void release_returnsToAvailable() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 40, "PO", "PO-1");
        i.apply(MovementType.OCCUPY, 40, "ORDER", "SO-1");

        i.apply(MovementType.RELEASE, 40, "ORDER", "SO-1");
        assertEquals(40, i.getQtyAvailable());
        assertEquals(0, i.getQtyOccupied());
    }

    @Test
    void negativeQuota_impossible() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 10, "PO", "PO-1");
        // 释放超过占用量 → occupied 为负被拒
        assertThrows(IllegalStateException.class,
                () -> i.apply(MovementType.RELEASE, 1, "ORDER", "SO-1"));
    }

    @Test
    void lowStock_eventPublished_whenBelowReorderPoint() {
        StockItem i = new StockItem("stk-2", "SKU-B", "wh-01", 20, null);
        i.loadQuotas(0, 0, 0, 0);
        i.apply(MovementType.INBOUND, 15, "PO", "PO-1");  // 15 ≤ 20 触发低水位

        long lowEvents = i.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.inventory.domain.event.StockLowEvent)
                .count();
        assertEquals(1, lowEvents, "可用 ≤ 再订货点应发低水位事件");
    }

    @Test
    void noLowStock_event_whenAboveReorderPoint() {
        StockItem i = new StockItem("stk-3", "SKU-C", "wh-01", 10, null);
        i.loadQuotas(0, 0, 0, 0);
        i.apply(MovementType.INBOUND, 50, "PO", "PO-1");

        long lowEvents = i.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.inventory.domain.event.StockLowEvent)
                .count();
        assertEquals(0, lowEvents);
    }

    @Test
    void adjust_directQuotaCorrection() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 100, "PO", "PO-1");

        i.adjustQuota(StockQuota.AVAILABLE, -3, "AUDIT", "ADJ-1");  // 账实盘亏 3
        assertEquals(97, i.getQtyAvailable());

        assertThrows(IllegalArgumentException.class,
                () -> i.adjustQuota(StockQuota.AVAILABLE, 0, "AUDIT", "ADJ-2"),
                "调整量 0 应拒绝");
    }

    @Test
    void frozen_stock_rejectsMovement() {
        StockItem i = newItem();
        i.apply(MovementType.INBOUND, 10, "PO", "PO-1");
        i.freeze();
        assertThrows(IllegalStateException.class,
                () -> i.apply(MovementType.OCCUPY, 1, "ORDER", "SO-1"),
                "冻结库存禁止口径变更");
        i.unfreeze();
        assertDoesNotThrow(() -> i.apply(MovementType.OCCUPY, 1, "ORDER", "SO-1"));
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new StockItem("s", "", "wh", 0, null), "SKU 必填");
        assertThrows(IllegalArgumentException.class,
                () -> new StockItem("s", "SKU", "", 0, null), "仓库必填");
        assertThrows(IllegalArgumentException.class,
                () -> new StockItem("s", "SKU", "wh", -1, null), "再订货点非负");
    }
}
