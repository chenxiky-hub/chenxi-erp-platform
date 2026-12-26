package cn.chenxiky.fulfillment;

import cn.chenxiky.fulfillment.domain.model.OutboundLine;
import cn.chenxiky.fulfillment.domain.model.OutboundOrder;
import cn.chenxiky.fulfillment.domain.model.OutboundStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 出库单聚合测试：状态机 / 拣货回填 / trackingNo 衔接 / 事件。
 */
class OutboundOrderTest {

    private OutboundOrder newOrder() {
        OutboundOrder o = new OutboundOrder("ob-1", "OB20261226-000001", "ord-1",
                "SC20261226-000001", "shop-01", "EBAY", "wh-01", null);
        o.addLine(new OutboundLine("obl-1", "ob-1", "SKU-A", 10));
        o.addLine(new OutboundLine("obl-2", "ob-1", "SKU-B", 5));
        return o;
    }

    @Test
    void fullLifecycle_toShipped() {
        OutboundOrder o = newOrder();
        assertEquals(OutboundStatus.CREATED, o.getStatus());

        o.markAllocated();
        assertEquals(OutboundStatus.ALLOCATED, o.getStatus());

        o.startPicking();
        o.pick("obl-1", 10);
        o.pick("obl-2", 5);
        o.completePicking();
        assertEquals(OutboundStatus.PICKED, o.getStatus());

        o.ship("TRK1234567890");
        assertEquals(OutboundStatus.SHIPPED, o.getStatus());
        assertEquals("TRK1234567890", o.getTrackingNo());
        assertEquals(1, o.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.fulfillment.domain.event.ShippedEvent).count());
    }

    @Test
    void ship_requiresTrackingNo() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        o.startPicking();
        o.pick("obl-1", 10);
        o.pick("obl-2", 5);
        o.completePicking();
        assertThrows(IllegalArgumentException.class, () -> o.ship(null),
                "trackingNo 必填（物流域衔接键——D8 卡单解法）");
        assertThrows(IllegalArgumentException.class, () -> o.ship(" "));
    }

    @Test
    void ship_requiresPicked() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        assertThrows(IllegalStateException.class, () -> o.ship("TRK-1"),
                "未拣货不可标发");
    }

    @Test
    void allocationFailed_staysCreated_publishesEvent() {
        OutboundOrder o = newOrder();
        o.markAllocationFailed("SKU-A 可用量不足");
        assertEquals(OutboundStatus.CREATED, o.getStatus());
        assertTrue(o.getRemark().contains("占用失败"));
        assertEquals(1, o.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.fulfillment.domain.event.AllocationFailedEvent).count());
    }

    @Test
    void pick_exceedsOrdered_rejected() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        o.startPicking();
        assertThrows(IllegalArgumentException.class, () -> o.pick("obl-1", 11),
                "实拣不能超过应拣");
    }

    @Test
    void pick_nonPositive_rejected() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        o.startPicking();
        assertThrows(IllegalArgumentException.class, () -> o.pick("obl-1", 0));
    }

    @Test
    void completePicking_requiresAllLinesPicked() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        o.startPicking();
        o.pick("obl-1", 10);
        assertThrows(IllegalStateException.class, o::completePicking,
                "有行未拣不可完成");
        o.pick("obl-2", 5);
        assertDoesNotThrow(o::completePicking);
    }

    @Test
    void cancel_afterAllocation_allowed() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        assertTrue(o.hasAllocation(), "ALLOCATED 态取消需释放占用");
        o.cancel("订单取消");
        assertEquals(OutboundStatus.CANCELLED, o.getStatus());
        assertEquals("订单取消", o.getCancelReason());
    }

    @Test
    void cancel_created_rejected() {
        OutboundOrder o = newOrder();
        assertFalse(o.hasAllocation());
        assertThrows(IllegalStateException.class, () -> o.cancel("x"),
                "CREATED 未占用，不走取消流程");
    }

    @Test
    void cancel_shipped_rejected() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        o.startPicking();
        o.pick("obl-1", 10);
        o.pick("obl-2", 5);
        o.completePicking();
        o.ship("TRK-1");
        assertThrows(IllegalStateException.class, () -> o.cancel("x"), "SHIPPED 终态不可取消");
    }

    @Test
    void lineManipulation_afterAllocated_rejected() {
        OutboundOrder o = newOrder();
        o.markAllocated();
        assertThrows(IllegalStateException.class,
                () -> o.addLine(new OutboundLine("obl-3", "ob-1", "SKU-C", 1)));
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new OutboundOrder("ob", "OB1", "", "SC1", "shop", "EBAY", "wh", null),
                "订单 ID 必填");
        assertThrows(IllegalArgumentException.class,
                () -> new OutboundOrder("ob", "OB1", "ord", "SC1", "shop", "EBAY", "", null),
                "仓库必填");
        assertThrows(IllegalArgumentException.class,
                () -> new OutboundLine("l", "ob", "", 1), "行 SKU 必填");
    }
}
