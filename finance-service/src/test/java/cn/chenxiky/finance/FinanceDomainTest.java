package cn.chenxiky.finance;

import cn.chenxiky.finance.domain.model.DiffType;
import cn.chenxiky.finance.domain.model.Payment;
import cn.chenxiky.finance.domain.model.PaymentStatus;
import cn.chenxiky.finance.domain.model.ReconStatus;
import cn.chenxiky.finance.domain.model.Reconciliation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 财务聚合测试：三单核对（一致/四类差异）+ 付款状态机。
 */
class FinanceDomainTest {

    private static final BigDecimal TOL = new BigDecimal("0.01");

    private Reconciliation recon(String sc, BigDecimal order, BigDecimal bill, BigDecimal fee) {
        return new Reconciliation("rc-1", sc, "EBAY", order, bill, fee, "USD", TOL);
    }

    @Test
    void threeWayMatch_computesGrossProfit() {
        Reconciliation r = recon("SC-1", new BigDecimal("100.00"), new BigDecimal("100.00"),
                new BigDecimal("12.00"));
        r.reconcile();
        assertEquals(ReconStatus.MATCHED, r.getReconStatus());
        assertEquals(1, r.getReconStatus().code(), "方案口径：1 一致");
        assertEquals(0, r.getGrossProfit().compareTo(new BigDecimal("88.00")),
                "实际毛利 = 账单净 100 - 物流费 12");
        assertEquals(1, r.pullEvents().size(), "对账完成发事件（一致也发）");
    }

    @Test
    void withinTolerance_isMatched() {
        // |100.005 - 100.00| = 0.005 ≤ 0.01 → 一致（口径微差不算差异）
        Reconciliation r = recon("SC-2", new BigDecimal("100.00"), new BigDecimal("100.005"),
                new BigDecimal("10.00"));
        r.reconcile();
        assertEquals(ReconStatus.MATCHED, r.getReconStatus());
    }

    @Test
    void amountMismatch_diffClassified() {
        Reconciliation r = recon("SC-3", new BigDecimal("100.00"), new BigDecimal("93.50"),
                new BigDecimal("10.00"));
        r.reconcile();
        assertEquals(ReconStatus.MISMATCHED, r.getReconStatus());
        assertEquals(2, r.getReconStatus().code(), "方案口径：2 不一致");
        assertEquals(DiffType.AMOUNT_MISMATCH, r.getDiffType());
        assertEquals(0, r.getDiffAmount().compareTo(new BigDecimal("-6.50")));
        assertNull(r.getGrossProfit(), "金额不符时毛利不计");
    }

    @Test
    void billMissing_diffClassified() {
        Reconciliation r = recon("SC-4", new BigDecimal("100.00"), null, null);
        r.reconcile();
        assertEquals(DiffType.BILL_MISSING, r.getDiffType());
        assertEquals(0, r.getDiffAmount().compareTo(new BigDecimal("100.00")));
    }

    @Test
    void orderMissing_diffClassified() {
        Reconciliation r = recon("SC-5", null, new BigDecimal("88.00"), null);
        r.reconcile();
        assertEquals(DiffType.ORDER_MISSING, r.getDiffType());
        assertEquals(0, r.getDiffAmount().compareTo(new BigDecimal("88.00")));
    }

    @Test
    void feeMissing_amountsMatch() {
        Reconciliation r = recon("SC-6", new BigDecimal("100.00"), new BigDecimal("100.00"), null);
        r.reconcile();
        assertEquals(DiffType.FEE_MISSING, r.getDiffType(),
                "金额一致但无运费——毛利暂不计");
        assertNull(r.getGrossProfit());
    }

    @Test
    void bothMissing_dataAnomaly() {
        Reconciliation r = recon("SC-7", null, null, null);
        r.reconcile();
        assertEquals(DiffType.ORDER_MISSING, r.getDiffType());
        assertTrue(r.getDiffDetail().contains("均缺失"));
    }

    @Test
    void reconcileTwice_rejected() {
        Reconciliation r = recon("SC-8", new BigDecimal("1"), new BigDecimal("1"), null);
        r.reconcile();
        assertThrows(IllegalStateException.class, r::reconcile, "对账不可重算（幂等）");
    }

    @Test
    void paymentStateMachine_fullFlow() {
        Payment p = new Payment("pay-1", "PAY20261231-000001", "SUPPLIER", "SUP-001",
                "PO", "PO-1", new BigDecimal("5000"), "CNY", null);
        assertEquals(PaymentStatus.DRAFT, p.getStatus());

        p.submit();
        assertEquals(PaymentStatus.SUBMITTED, p.getStatus());

        p.approve();
        assertEquals(PaymentStatus.APPROVED, p.getStatus());

        p.pay();
        assertEquals(PaymentStatus.PAID, p.getStatus());
        assertNotNull(p.getPaidAt());
    }

    @Test
    void payment_reject_isTerminal() {
        Payment p = new Payment("pay-2", "PAY20261231-000002", "CARRIER", "UPS",
                "SHIPMENT_FEE", "SHP-1", new BigDecimal("100"), "USD", null);
        p.submit();
        p.reject("预算不足");
        assertEquals(PaymentStatus.REJECTED, p.getStatus());
        assertTrue(p.getRemark().contains("预算不足"));
        assertThrows(IllegalStateException.class, p::pay, "驳回终态不可支付");
    }

    @Test
    void payment_payWithoutApproval_rejected() {
        Payment p = new Payment("pay-3", "PAY20261231-000003", "PLATFORM", "AMZ",
                "PLATFORM_BILL", "B-1", new BigDecimal("50"), "USD", null);
        p.submit();
        assertThrows(IllegalStateException.class, p::pay, "未审批不可直接支付");
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Payment("p", "", "SUPPLIER", "S", "PO", "P", BigDecimal.ONE, null, null),
                "付款单号必填");
        assertThrows(IllegalArgumentException.class,
                () -> new Payment("p", "N", "", "S", "PO", "P", BigDecimal.ONE, null, null),
                "收款方类型必填");
        assertThrows(IllegalArgumentException.class,
                () -> new Payment("p", "N", "SUPPLIER", "S", "PO", "P", BigDecimal.ZERO, null, null),
                "金额必须为正");
        assertThrows(IllegalArgumentException.class,
                () -> new Reconciliation("r", "", "EBAY", null, null, null, "USD", null),
                "scOrderNo 必填");
    }
}
