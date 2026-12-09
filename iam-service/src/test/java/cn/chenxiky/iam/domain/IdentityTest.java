package cn.chenxiky.iam.domain;

import cn.chenxiky.iam.domain.event.IdentityDisabledEvent;
import cn.chenxiky.iam.domain.model.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 领域层单元测试：验证聚合不变量，不启动 Spring 容器。
 * 这些规则正是方案 3.1 的护栏：未审批无交易权限、离职只改状态发事件、绑定不重复。
 */
class IdentityTest {

    @Test
    void prospectCannotTransact() {
        Identity p = new Identity("id-1", IdType.PARTNER, "供应商", "13900000000",
                "vendor-1", null, IdentityStatus.PROSPECT);
        assertFalse(p.getStatus().canTransact(), "潜在供应商未审批不能有交易权限");
    }

    @Test
    void disableChangesStatusAndRegistersEvent() {
        Identity e = new Identity("id-2", IdType.EMPLOYEE, "员工", "13800000000",
                "org-1", "dept-1", IdentityStatus.ACTIVE);
        e.disable();
        assertEquals(IdentityStatus.DISABLED, e.getStatus());
        assertEquals(1, e.peekEvents().size());
        assertInstanceOf(IdentityDisabledEvent.class, e.peekEvents().get(0));
        assertFalse(e.getStatus().canTransact());

        // 幂等：再禁用一次不重复发事件
        e.disable();
        assertEquals(1, e.peekEvents().size());
    }

    @Test
    void duplicateBindingRejected() {
        Identity e = new Identity("id-3", IdType.EMPLOYEE, "员工", "13800000001",
                "org-1", "dept-1", IdentityStatus.ACTIVE);
        e.addBinding(new IdpBinding("b-1", "id-3", "dingtalk", "union-1", "org-1"));
        assertThrows(IllegalArgumentException.class, () ->
                e.addBinding(new IdpBinding("b-2", "id-3", "dingtalk", "union-1", "org-1")));
    }

    @Test
    void expiredGrantDeniesAccess() {
        AccessGrant expired = new AccessGrant("g-1", "id-4", AccessGrant.DataScope.TENANT,
                "read,write", "full", "business", Instant.now().minusSeconds(10), "approval-1");
        assertFalse(expired.allows("read", Instant.now()), "过期授权必须失效");

        AccessGrant valid = new AccessGrant("g-2", "id-4", AccessGrant.DataScope.TENANT,
                "read", "full", "business", null, "approval-2");
        assertTrue(valid.allows("read", Instant.now()));
        assertFalse(valid.allows("write", Instant.now()), "未授予的操作不能放行");
    }

    @Test
    void auditorScopeIsReadOnly() {
        assertFalse(AccessGrant.DataScope.GLOBAL_READ.allowsWrite(), "审计方可跨租户读但一律不可写");
    }
}
