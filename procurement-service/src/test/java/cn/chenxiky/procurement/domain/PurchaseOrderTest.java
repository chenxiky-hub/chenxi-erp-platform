package cn.chenxiky.procurement.domain;

import cn.chenxiky.procurement.domain.model.PoLine;
import cn.chenxiky.procurement.domain.model.PoStatus;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PO 状态机领域不变式单测（纯领域，无依赖）。
 * 覆盖：审批前不可下推、未盖章不可收货、超收容差、部分/全部收货、终态锁定。
 */
class PurchaseOrderTest {

    private static final BigDecimal RATIO = new BigDecimal("0.05");

    private PurchaseOrder newPo() {
        PurchaseOrder po = new PurchaseOrder("po-1", "PO-20261212-0001",
                "id-supplier-1", "CNY", "id-buyer", null, RATIO);
        po.addLine(new PoLine("l-1", "po-1", "SKU-A", bd("100"), bd("2.50"), null));
        po.addLine(new PoLine("l-2", "po-1", "SKU-B", bd("50"), bd("10.00"), null));
        return po;
    }

    @Test
    void issue_withoutApproval_isRejected() {
        PurchaseOrder po = newPo();
        po.submit();
        IllegalStateException ex = assertThrows(IllegalStateException.class, po::issue);
        assertTrue(ex.getMessage().contains("下推"), ex.getMessage());
        assertEquals(PoStatus.SUBMITTED, po.getStatus());
    }

    @Test
    void receive_withoutSeal_isRejected() {
        PurchaseOrder po = newPo();
        po.submit();
        po.approve("APPR-1");
        po.issue();
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> po.receive("l-1", bd("10")));
        assertTrue(ex.getMessage().contains("收货"), ex.getMessage());
    }

    @Test
    void overReceipt_beyondTolerance_isRejected() {
        PurchaseOrder po = newPo();
        po.submit();
        po.approve("APPR-1");
        po.issue();
        po.seal("https://files/seal-1.pdf");
        // SKU-A 下单 100，容差 5% → 上限 105；收到 105 后再收 1 应被拒
        po.receive("l-1", bd("105"));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> po.receive("l-1", bd("1")));
        assertTrue(ex.getMessage().contains("超收"), ex.getMessage());
    }

    @Test
    void overReceipt_exactlyAtCeiling_passes() {
        PurchaseOrder po = newPo();
        po.submit();
        po.approve("APPR-1");
        po.issue();
        po.seal("https://files/seal-1.pdf");
        po.receive("l-1", bd("105"));      // 100 × 1.05 = 105 顶格
        assertEquals(bd("105"), po.getLines().get(0).getReceivedQty());
    }

    @Test
    void partialThenFullReceive_movesStatusAndEmitsEvent() {
        PurchaseOrder po = newPo();
        po.submit();
        po.approve("APPR-1");
        po.issue();
        po.seal("https://files/seal-1.pdf");

        po.receive("l-1", bd("100"));
        assertEquals(PoStatus.PARTIAL, po.getStatus());

        po.receive("l-2", bd("50"));
        assertEquals(PoStatus.RECEIVED, po.getStatus());
        assertEquals(1, po.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.procurement.domain.event.PoReceivedEvent)
                .count());
    }

    @Test
    void settle_onlyAfterReceived() {
        PurchaseOrder po = newPo();
        po.submit();
        po.approve("APPR-1");
        po.issue();
        po.seal("https://files/seal-1.pdf");
        assertThrows(IllegalStateException.class, po::settle); // PARTIAL 不可结算
        po.receive("l-1", bd("100"));
        po.receive("l-2", bd("50"));
        po.settle();
        assertEquals(PoStatus.SETTLED, po.getStatus());
        assertTrue(po.getStatus().isTerminal());
        // 终态锁定
        assertThrows(IllegalStateException.class, () -> po.receive("l-1", bd("1")));
    }

    @Test
    void addLine_onlyInDraft() {
        PurchaseOrder po = newPo();
        po.submit();
        assertThrows(IllegalStateException.class,
                () -> po.addLine(new PoLine("l-3", "po-1", "SKU-C", bd("1"), bd("1"), null)));
    }

    @Test
    void duplicateSkuLine_isRejected() {
        PurchaseOrder po = newPo();
        assertThrows(IllegalStateException.class,
                () -> po.addLine(new PoLine("l-3", "po-1", "SKU-A", bd("1"), bd("1"), null)));
    }

    @Test
    void rejectLeadsToTerminal() {
        PurchaseOrder po = newPo();
        po.submit();
        po.reject("APPR-2");
        assertEquals(PoStatus.REJECTED, po.getStatus());
        assertTrue(po.getStatus().isTerminal());
    }

    private static BigDecimal bd(String v) { return new BigDecimal(v); }
}
