package cn.chenxiky.iam.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.iam.domain.event.IdentityActivatedEvent;
import cn.chenxiky.iam.domain.event.IdentityDisabledEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Identity 聚合根：一个自然人一条主记录，权限、审计、离职都只认它。
 *
 * <p>聚合边界：Identity 是根，idp_binding 和 AccessGrant 是聚合内的实体。
 * 一个人有几种登录方式就有几条 binding，但主体身份只有这一条。
 */
public class Identity extends AggregateRoot<String> {

    private final String identityId;
    private final IdType idType;
    private final String name;
    private final String mobile;
    private String orgId;
    private String deptId;
    private IdentityStatus status;
    private final List<IdpBinding> bindings = new ArrayList<>();
    private final List<AccessGrant> grants = new ArrayList<>();

    public Identity(String identityId, IdType idType, String name, String mobile,
                    String orgId, String deptId, IdentityStatus status) {
        this.identityId = identityId;
        this.idType = idType;
        this.name = name;
        this.mobile = mobile;
        this.orgId = orgId;
        this.deptId = deptId;
        this.status = status;
    }

    @Override
    public String id() {
        return identityId;
    }

    public IdType getIdType() { return idType; }
    public String getName() { return name; }
    public String getMobile() { return mobile; }
    public String getOrgId() { return orgId; }
    public String getDeptId() { return deptId; }
    public IdentityStatus getStatus() { return status; }
    public List<IdpBinding> getBindings() { return List.copyOf(bindings); }
    public List<AccessGrant> getGrants() { return List.copyOf(grants); }

    public void addBinding(IdpBinding binding) {
        boolean duplicate = bindings.stream()
                .anyMatch(b -> b.idpType().equals(binding.idpType())
                        && b.externalId().equals(binding.externalId()));
        if (duplicate) {
            throw new IllegalArgumentException("重复的 externalId：" + binding.idpType() + "/" + binding.externalId());
        }
        this.bindings.add(binding);
    }

    public void grant(AccessGrant g) {
        this.grants.add(g);
    }

    /** 离职：只改状态，不删记录——保住历史单据的 identity_id 和审计链。 */
    public void disable() {
        if (this.status == IdentityStatus.DISABLED) {
            return;
        }
        this.status = IdentityStatus.DISABLED;
        registerEvent(new IdentityDisabledEvent(
                DomainEventMeta.next(), identityId, java.time.Instant.now()));
    }

    /**
     * 准入审批通过才给交易权限：未审批绝不能有交易权限。
     * 供应商自助注册路径是 status=PROSPECT，本方法把它升级成 ACTIVE。
     */
    public void activate(String approvalId) {
        if (this.status == IdentityStatus.ACTIVE) {
            return;
        }
        this.status = IdentityStatus.ACTIVE;
        registerEvent(new IdentityActivatedEvent(
                DomainEventMeta.next(), identityId, approvalId, java.time.Instant.now()));
    }

    private static final class DomainEventMeta {
        static cn.chenxiky.common.ddd.DomainEvent.Meta next() {
            return cn.chenxiky.common.ddd.DomainEvent.meta();
        }
    }
}
