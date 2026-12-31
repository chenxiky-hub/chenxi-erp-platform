package cn.chenxiky.audit;

import cn.chenxiky.audit.domain.model.AuditLog;
import cn.chenxiky.audit.domain.model.ExportRequest;
import cn.chenxiky.audit.domain.model.ExportStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 审计域测试：留痕不可变 + 导出状态机 + 强制用途。
 */
class AuditDomainTest {

    @Test
    void auditLog_immutableAppendOnly() {
        AuditLog log = new AuditLog("log-1", "id-auditor-1", "AUDITOR", "READ_VIEW",
                "finance", "SC-123", "年度审计", 10, null, "127.0.0.1", "UA",
                Instant.now());
        assertEquals("id-auditor-1", log.getIdentityId());
        assertEquals("READ_VIEW", log.getAction());
        assertNotNull(log.getOccurredAt());
        // 全字段 final——append-only 值对象不可变（编译期保证）
    }

    @Test
    void auditLog_requiresPurpose() {
        assertThrows(IllegalArgumentException.class,
                () -> new AuditLog("l", "id", "AUDITOR", "READ_VIEW", "order",
                        null, null, 0, null, null, null, null),
                "留痕用途必填（方案红线：强制声明）");
        assertThrows(IllegalArgumentException.class,
                () -> new AuditLog("l", "", "AUDITOR", "READ_VIEW", "order",
                        null, "x", 0, null, null, null, null),
                "访问者身份必填");
    }

    @Test
    void exportStateMachine_fullFlow() {
        ExportRequest exp = new ExportRequest("exp-1", "EXP20261231-000001", "id-auditor-1",
                "order", "2026-12 EBAY 全部订单", "年度审计");
        assertEquals(ExportStatus.PENDING, exp.getStatus());

        exp.approve("audit-admin");
        assertEquals(ExportStatus.APPROVED, exp.getStatus());

        exp.execute(42);
        assertEquals(ExportStatus.EXECUTED, exp.getStatus());
        assertEquals(42, exp.getRowCount());
        assertNotNull(exp.getWatermark(), "导出落水印");
        assertTrue(exp.getWatermark().contains("id-auditor-1"));
    }

    @Test
    void export_executeRequiresApproval() {
        ExportRequest exp = new ExportRequest("exp-2", "EXP20261231-000002", "id-1",
                "inventory", "全部库存", "盘点审计");
        assertThrows(IllegalStateException.class, () -> exp.execute(1),
                "未审批不可执行导出");
    }

    @Test
    void export_rejectIsTerminal() {
        ExportRequest exp = new ExportRequest("exp-3", "EXP20261231-000003", "id-1",
                "finance", "付款记录", "审计");
        exp.reject("audit-admin");
        assertEquals(ExportStatus.REJECTED, exp.getStatus());
        assertThrows(IllegalStateException.class, () -> exp.execute(1),
                "驳回终态不可执行");
    }

    @Test
    void export_doubleApprove_rejected() {
        ExportRequest exp = new ExportRequest("exp-4", "EXP20261231-000004", "id-1",
                "logistics", "运单", "审计");
        exp.approve("a");
        assertThrows(IllegalStateException.class, () -> exp.approve("b"),
                "不可重复审批");
    }

    @Test
    void export_requiresReason() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExportRequest("e", "N", "id", "order", "scope", ""),
                "导出事由必填");
        assertThrows(IllegalArgumentException.class,
                () -> new ExportRequest("e", "N", "", "order", "scope", "理由"),
                "申请人必填");
    }
}
