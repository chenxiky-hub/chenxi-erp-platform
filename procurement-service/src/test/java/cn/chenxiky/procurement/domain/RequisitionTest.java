package cn.chenxiky.procurement.domain;

import cn.chenxiky.procurement.domain.model.ReqLine;
import cn.chenxiky.procurement.domain.model.Requisition;
import cn.chenxiky.procurement.domain.model.RequisitionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 备货需求领域测试：电商采购源头。
 * 覆盖：供应商拆单分组、转出超量守卫、全部转完闭环、状态守卫。
 */
class RequisitionTest {

    private Requisition newReq() {
        Requisition req = new Requisition("req-1", "REQ-20261216-0001",
                "PLAN", "id-planner", "双旦大促备货");
        req.addLine(new ReqLine("r1", "req-1", "SKU-A", bd("100"), "id-sup-a", null));
        req.addLine(new ReqLine("r2", "req-1", "SKU-B", bd("50"), "id-sup-b", null));
        req.addLine(new ReqLine("r3", "req-1", "SKU-C", bd("80"), "id-sup-a", null));  // 与 SKU-A 同供应商
        return req;
    }

    @Test
    void groupBySupplier_mergesSameSupplier() {
        Requisition req = newReq();
        req.submit();
        req.approve();
        Map<String, java.util.List<ReqLine>> groups = req.groupBySupplier();
        assertEquals(2, groups.size(), "三个行两个供应商 → 两组（拆单）");
        assertEquals(2, groups.get("id-sup-a").size(), "同供应商两行合并");
        assertEquals(1, groups.get("id-sup-b").size());
    }

    @Test
    void group_requiresApproved() {
        Requisition req = newReq();  // DRAFT
        assertThrows(IllegalStateException.class, req::groupBySupplier);
        req.submit();
        // SUBMITTED 也不行（需审批）
        assertThrows(IllegalStateException.class, req::groupBySupplier);
    }

    @Test
    void convert_cannotExceedDemand() {
        Requisition req = newReq();
        req.submit();
        req.approve();
        // SKU-A 需求 100，转 110 应被拒
        assertThrows(IllegalStateException.class, () -> req.markConverted("r1", bd("110")));
    }

    @Test
    void allConverted_movesToTerminalAndEmits() {
        Requisition req = newReq();
        req.submit();
        req.approve();
        assertFalse(req.markConverted("r1", bd("100")));
        assertFalse(req.markConverted("r2", bd("50")));
        assertTrue(req.markConverted("r3", bd("80")));
        assertEquals(RequisitionStatus.CONVERTED, req.getStatus());
        assertTrue(req.getStatus().isTerminal());
        // 转完不能再转
        assertThrows(IllegalStateException.class, req::groupBySupplier);
    }

    @Test
    void submit_requiresLines() {
        Requisition empty = new Requisition("req-x", "REQ-20261216-0002",
                "MANUAL", "id-user", null);
        assertThrows(IllegalStateException.class, empty::submit);
    }

    @Test
    void approvalFlow_submitApproveReject() {
        Requisition req = newReq();
        req.submit();
        assertEquals(RequisitionStatus.SUBMITTED, req.getStatus());
        req.approve();
        assertEquals(RequisitionStatus.APPROVED, req.getStatus());
        // APPROVED 不可重复审批
        assertThrows(IllegalStateException.class, req::approve);
    }

    @Test
    void reject_isTerminal() {
        Requisition req = newReq();
        req.submit();
        req.reject();
        assertEquals(RequisitionStatus.REJECTED, req.getStatus());
        assertTrue(req.getStatus().isTerminal());
    }

    @Test
    void lineRequiresSupplier() {
        Requisition req = new Requisition("req-y", "REQ-20261216-0003",
                "MANUAL", "id-user", null);
        assertThrows(IllegalArgumentException.class,
                () -> req.addLine(new ReqLine("l", "req-y", "SKU-X", bd("1"), "", null)));
    }

    private static BigDecimal bd(String v) { return new BigDecimal(v); }
}
