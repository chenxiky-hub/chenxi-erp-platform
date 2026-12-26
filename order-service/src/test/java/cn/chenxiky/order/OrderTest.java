package cn.chenxiky.order;

import cn.chenxiky.order.domain.model.Order;
import cn.chenxiky.order.domain.model.OrderLine;
import cn.chenxiky.order.domain.model.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 订单聚合测试：状态机 / 清洗 / 金额汇总 / 事件。
 */
class OrderTest {

    private Order newOrder() {
        return new Order("ord-1", "SC20261226-000001", "EBAY-12345",
                "shop-01", "EBAY", "USD", null);
    }

    private OrderLine line(String sku, int qty, String price) {
        return new OrderLine("ol-1", "ord-1", sku, null, qty, new BigDecimal(price));
    }

    @Test
    void create_withLines_totalAutoCalc() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 2, "10.50"));   // 21.00
        o.addLine(line("SKU-B", 1, "8.00"));    // 8.00
        assertEquals(0, o.getTotalAmount().compareTo(new BigDecimal("29.00")));
        assertEquals(OrderStatus.CREATED, o.getStatus());
    }

    @Test
    void pay_happyPath_publishesPaidEvent() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.fillAddress("John", "138", "US", "CA", "LA", "1 Main St", "90001");
        o.pay();
        assertEquals(OrderStatus.PAID, o.getStatus());
        assertEquals(1, o.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.order.domain.event.OrderPaidEvent).count());
    }

    @Test
    void dirtyOrder_cannotPay() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.markDirty("缺收货地址");
        assertEquals("DIRTY", o.getCleanStatus());
        IllegalStateException e = assertThrows(IllegalStateException.class, o::pay);
        assertTrue(e.getMessage().contains("脏单"));
    }

    @Test
    void fix_restoresCleanable() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.markDirty("缺收货地址");
        o.fix();
        assertEquals("FIXED", o.getCleanStatus());
        assertNull(o.getDirtyReason());
        o.fillAddress("John", "138", "US", "CA", "LA", "1 Main St", "90001");
        assertDoesNotThrow(o::pay);
    }

    @Test
    void pay_twice_rejected() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.pay();
        assertThrows(IllegalStateException.class, o::pay, "重复支付必须拒绝");
    }

    @Test
    void pay_withoutAddress_allowed_butDirtyBlocked() {
        // 无地址不自动标脏（接入层判定），聚合只拦 DIRTY 标记
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        assertDoesNotThrow(o::pay);
    }

    @Test
    void cancel_afterPaid_publishesCancelledEvent() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.pay();
        o.cancel("买家取消");
        assertEquals(OrderStatus.CANCELLED, o.getStatus());
        assertEquals(1, o.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.order.domain.event.OrderCancelledEvent).count());
        assertTrue(o.getRemark().contains("买家取消"));
    }

    @Test
    void cancel_twice_rejected() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.cancel("x");
        assertThrows(IllegalStateException.class, () -> o.cancel("y"), "终态不可再取消");
    }

    @Test
    void addLine_afterPaid_rejected() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 1, "10.00"));
        o.pay();
        assertThrows(IllegalStateException.class, () -> o.addLine(line("SKU-B", 1, "5.00")));
    }

    @Test
    void invalidLine_rejected() {
        Order o = newOrder();
        assertThrows(IllegalArgumentException.class, () -> o.addLine(line("", 1, "10")));
        assertThrows(IllegalArgumentException.class, () -> o.addLine(line("SKU", 0, "10")));
        assertThrows(IllegalArgumentException.class, () -> o.addLine(line("SKU", 1, "-1")));
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Order("o", "", "P1", "shop", "EBAY", "USD", null), "scOrderNo 必填");
        assertThrows(IllegalArgumentException.class,
                () -> new Order("o", "SC1", "", "shop", "EBAY", "USD", null), "平台单号必填");
    }

    @Test
    void mapAccess_onLines_forEventPayload() {
        Order o = newOrder();
        o.addLine(line("SKU-A", 2, "10.50"));
        Map<String, Object> view = Map.of("sku", o.getLines().get(0).getSkuCode());
        assertEquals("SKU-A", view.get("sku"));
    }
}
