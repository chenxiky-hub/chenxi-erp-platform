package cn.chenxiky.procurement.domain;

import cn.chenxiky.procurement.domain.model.PrLine;
import cn.chenxiky.procurement.domain.model.PrStatus;
import cn.chenxiky.procurement.domain.model.PurchaseRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 请购单（PR）领域测试：跟单工作台不变式。
 * 覆盖：补价守卫、未补价不可确认、下推拆单、转出超量、终态。
 */
class PurchaseRequestTest {

    private PurchaseRequest newPr() {
        PurchaseRequest pr = new PurchaseRequest("pr-1", "PR-20261216-0001",
                "req-1", "id-merchandiser", "大促备货");
        pr.addLine(new PrLine("pl1", "pr-1", "SKU-A", bd("100"), "id-sup-a", null));
        pr.addLine(new PrLine("pl2", "pr-1", "SKU-B", bd("50"), "id-sup-b", null));
        pr.addLine(new PrLine("pl3", "pr-1", "SKU-C", bd("80"), "id-sup-a", null));
        return pr;
    }

    @Test
    void confirmWithoutPrice_isRejected() {
        PurchaseRequest pr = newPr();
        IllegalStateException ex = assertThrows(IllegalStateException.class, pr::confirm);
        assertTrue(ex.getMessage().contains("未补价"), ex.getMessage());
    }

    @Test
    void priceLine_requiresPositive() {
        PurchaseRequest pr = newPr();
        assertThrows(IllegalArgumentException.class,
                () -> pr.confirmLine("pl1", bd("0"), null));
    }

    @Test
    void confirmAfterPricing_passes() {
        PurchaseRequest pr = newPr();
        pr.confirmLine("pl1", bd("2.5"), null);
        pr.confirmLine("pl2", bd("10"), null);
        pr.confirmLine("pl3", bd("3"), null);
        pr.confirm();
        assertEquals(PrStatus.CONFIRMED, pr.getStatus());
    }

    @Test
    void groupBySupplier_afterConfirm() {
        PurchaseRequest pr = newPr();
        pr.confirmLine("pl1", bd("2.5"), null);
        pr.confirmLine("pl2", bd("10"), null);
        pr.confirmLine("pl3", bd("3"), null);
        pr.confirm();
        Map<String, java.util.List<PrLine>> groups = pr.groupBySupplier();
        assertEquals(2, groups.size());
        assertEquals(2, groups.get("id-sup-a").size());
    }

    @Test
    void issueBeforeConfirm_isRejected() {
        PurchaseRequest pr = newPr();
        assertThrows(IllegalStateException.class, pr::groupBySupplier);
    }

    @Test
    void convertExceedsQty_isRejected() {
        PurchaseRequest pr = newPr();
        pr.confirmLine("pl1", bd("2.5"), null);
        pr.confirmLine("pl2", bd("10"), null);
        pr.confirmLine("pl3", bd("3"), null);
        pr.confirm();
        assertThrows(IllegalStateException.class, () -> pr.markConverted("pl1", bd("101")));
    }

    @Test
    void allConverted_movesToTerminal() {
        PurchaseRequest pr = newPr();
        pr.confirmLine("pl1", bd("2.5"), null);
        pr.confirmLine("pl2", bd("10"), null);
        pr.confirmLine("pl3", bd("3"), null);
        pr.confirm();
        assertFalse(pr.markConverted("pl1", bd("100")));
        assertFalse(pr.markConverted("pl2", bd("50")));
        assertTrue(pr.markConverted("pl3", bd("80")));
        assertEquals(PrStatus.CONVERTED, pr.getStatus());
        assertTrue(pr.getStatus().isTerminal());
    }

    @Test
    void supplierCanChangeDuringPricing() {
        PurchaseRequest pr = newPr();
        pr.confirmLine("pl1", bd("2.5"), "id-sup-new");  // 跟单换供应商
        assertEquals("id-sup-new", pr.getLines().get(0).getSupplierId());
    }

    private static BigDecimal bd(String v) { return new BigDecimal(v); }
}
