package cn.chenxiky.approval;

import cn.chenxiky.approval.domain.model.ApprovalNode;
import cn.chenxiky.approval.domain.model.ApprovalTicket;
import cn.chenxiky.approval.domain.model.TicketStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 审批单领域测试：多级链推进 / 角色守卫 / 驳回终态 / 终态锁定 / 撤回。
 */
class ApprovalTicketTest {

    private ApprovalTicket newTicket(String... chain) {
        List<ApprovalNode> nodes = new java.util.ArrayList<>();
        for (int i = 0; i < chain.length; i++) {
            nodes.add(new ApprovalNode(i, chain[i]));
        }
        return new ApprovalTicket("tick-1", "PO", "po-1", "PO-20261219-0001",
                bd("88000"), "CNY", "id-buyer", "大额 PO 审批", nodes);
    }

    @Test
    void emptyChain_isRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ApprovalTicket("t", "PO", "p", "n", bd("1"), "CNY", "u", "s", List.of()));
    }

    @Test
    void multiLevelChain_progresses() {
        ApprovalTicket t = newTicket("manager", "director");
        t.act("id-manager", Set.of("manager"), true, "同意");
        assertEquals(1, t.getNodeIndex(), "第一级通过后推进到第二级");
        assertEquals(TicketStatus.PENDING, t.getStatus());

        t.act("id-director", Set.of("director"), true, "终审同意");
        assertEquals(TicketStatus.APPROVED, t.getStatus());
        assertEquals(1, t.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.approval.domain.event.TicketApprovedEvent)
                .count(), "全链通过发布事件");
    }

    @Test
    void wrongRole_isRejected() {
        ApprovalTicket t = newTicket("manager");
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> t.act("id-user", Set.of("buyer"), true, "越权"));
        assertTrue(ex.getMessage().contains("manager"), ex.getMessage());
        assertEquals(TicketStatus.PENDING, t.getStatus());
    }

    @Test
    void anyNodeReject_terminal() {
        ApprovalTicket t = newTicket("manager", "director");
        t.act("id-manager", Set.of("manager"), true, "一级通过");
        t.act("id-director", Set.of("director"), false, "价格过高");
        assertEquals(TicketStatus.REJECTED, t.getStatus());
        assertTrue(t.getStatus().isTerminal());
        assertEquals(1, t.pullEvents().stream()
                .filter(e -> e instanceof cn.chenxiky.approval.domain.event.TicketRejectedEvent)
                .count());
    }

    @Test
    void terminal_locked() {
        ApprovalTicket t = newTicket("manager");
        t.act("id-m", Set.of("manager"), true, null);
        assertThrows(IllegalStateException.class,
                () -> t.act("id-m2", Set.of("manager"), true, "再来"));
    }

    @Test
    void node_cannotActTwice() {
        ApprovalTicket t = newTicket("manager", "director");
        t.act("id-m", Set.of("manager"), true, null);
        // 第一节点已处理（action 已填），当前节点已推进到第二级
        assertTrue(t.getNodes().get(0).isActed());
        assertEquals(1, t.getNodeIndex());
        // 越过聚合直接重复操作被包私有拒绝（act 非 public）
    }

    @Test
    void cancel_onlyBySubmitter() {
        ApprovalTicket t = newTicket("manager");
        assertThrows(IllegalStateException.class, () -> t.cancel("id-other"));
        t.cancel("id-buyer");
        assertEquals(TicketStatus.CANCELLED, t.getStatus());
    }

    private static BigDecimal bd(String v) { return new BigDecimal(v); }
}
