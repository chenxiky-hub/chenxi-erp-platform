package cn.chenxiky.planning;

import cn.chenxiky.planning.domain.model.ReplenishRequest;
import cn.chenxiky.planning.domain.model.ReplenishStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 备货需求聚合测试：z 值补货公式 / OTB 卡控 / 状态机 / 事件。
 */
class ReplenishRequestTest {

    private ReplenishRequest newReq(int forecast, int available, int reorderPoint) {
        return new ReplenishRequest("req-1", "REQ20261226-00001", "SKU-A", "wh-01",
                forecast, new BigDecimal("1.5"), available, reorderPoint,
                new BigDecimal("10.00"), "planner", null);
    }

    @Test
    void zValueFormula_suggestedQty() {
        // 建议量 = ceil(预测 × z) − 可用 + 再订货点
        // = ceil(100 × 1.5) − 20 + 10 = 150 − 10 = 140
        ReplenishRequest r = newReq(100, 20, 10);
        assertEquals(140, r.getSuggestedQty());
        // 预算 = 140 × 10 = 1400
        assertEquals(0, r.getOtbBudget().compareTo(new BigDecimal("1400.00")));
    }

    @Test
    void suggestedQty_neverNegative() {
        // 可用 500 远大于需求 → 建议量下限 0
        ReplenishRequest r = newReq(100, 500, 10);
        assertEquals(0, r.getSuggestedQty());
    }

    @Test
    void submit_requiresOtbPassed() {
        ReplenishRequest r = newReq(100, 20, 10);
        assertThrows(IllegalStateException.class, () -> r.submit("ticket-1"),
                "OTB 未通过不可提交");
        r.checkOtb(new BigDecimal("5000"), BigDecimal.ZERO);
        assertDoesNotThrow(() -> r.submit("ticket-1"));
        assertEquals(ReplenishStatus.SUBMITTED, r.getStatus());
    }

    @Test
    void otbCheck_failsWhenBudgetInsufficient() {
        ReplenishRequest r = newReq(100, 20, 10);  // 预算 1400
        assertFalse(r.checkOtb(new BigDecimal("1000"), BigDecimal.ZERO),
                "额度 1000 < 消耗 1400 应卡控");
        assertTrue(r.checkOtb(new BigDecimal("2000"), BigDecimal.ZERO));
    }

    @Test
    void otbCheck_considersUsedAmount() {
        ReplenishRequest r = newReq(100, 20, 10);  // 预算 1400
        assertFalse(r.checkOtb(new BigDecimal("2000"), new BigDecimal("700")),
                "剩余 1300 < 1400 应卡控");
    }

    @Test
    void approve_publishesReplenishEvent() {
        ReplenishRequest r = newReq(100, 20, 10);
        r.checkOtb(new BigDecimal("5000"), BigDecimal.ZERO);
        r.submit("ticket-1");
        r.approve();
        assertEquals(ReplenishStatus.APPROVED, r.getStatus());
        assertEquals(1, r.pullEvents().size(), "审批通过发补货需求事件");
    }

    @Test
    void reject_isTerminalWithReason() {
        ReplenishRequest r = newReq(100, 20, 10);
        r.checkOtb(new BigDecimal("5000"), BigDecimal.ZERO);
        r.submit("ticket-1");
        r.reject("预算不足");
        assertEquals(ReplenishStatus.REJECTED, r.getStatus());
        assertTrue(r.getRemark().contains("预算不足"));
    }

    @Test
    void convert_requiresApproved() {
        ReplenishRequest r = newReq(100, 20, 10);
        assertThrows(IllegalStateException.class, () -> r.markConverted("PO-1"),
                "DRAFT 不可下推");
        r.checkOtb(new BigDecimal("5000"), BigDecimal.ZERO);
        r.submit("ticket-1");
        r.approve();
        r.markConverted("PO-1");
        assertEquals(ReplenishStatus.CONVERTED, r.getStatus());
        assertTrue(r.getRemark().contains("PO-1"));
    }

    @Test
    void adjustQty_onlyInDraftOrSubmitted() {
        ReplenishRequest r = newReq(100, 20, 10);
        r.adjustTotalQty(50);
        assertEquals(50, r.getTotalQty());
        r.checkOtb(new BigDecimal("5000"), BigDecimal.ZERO);
        r.submit("t");
        r.approve();
        assertThrows(IllegalStateException.class, () -> r.adjustTotalQty(10),
                "APPROVED 后不可调数量");
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ReplenishRequest("r", "N", "", "wh", 1, BigDecimal.ONE, 0, 0,
                        BigDecimal.ONE, "u", null), "SKU 必填");
        assertThrows(IllegalArgumentException.class,
                () -> new ReplenishRequest("r", "N", "SKU", "wh", -1, BigDecimal.ONE, 0, 0,
                        BigDecimal.ONE, "u", null), "预测量非负");
        assertThrows(IllegalArgumentException.class,
                () -> new ReplenishRequest("r", "N", "SKU", "wh", 1, null, 0, 0,
                        BigDecimal.ONE, "u", null), "z 值必填");
        assertThrows(IllegalArgumentException.class,
                () -> new ReplenishRequest("r", "N", "SKU", "wh", 1, BigDecimal.ONE, 0, 0,
                        BigDecimal.ZERO, "u", null), "成本必须为正");
    }
}
