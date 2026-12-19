package cn.chenxiky.approval.domain.model;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 审批流配置聚合：一个业务类型一条配置（页面可改，即时生效）。
 *
 * <p>配置内容：审批号前缀 + 档位规则（金额上限 → 审批链）。
 * JSON 落库，应用服务直读（量小不缓存或短缓存）。
 */
public class ApprovalFlowConfig {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final String configId;
    private final String bizType;
    private String bizName;            // 展示名：采购单/备货需求…
    private String ticketPrefix;       // 审批号前缀（APPR-PO…）
    private List<Tier> tiers = new ArrayList<>();
    private boolean enabled;
    private String remark;
    private String updatedBy;

    public ApprovalFlowConfig(String configId, String bizType, String bizName,
                              String ticketPrefix, boolean enabled, String remark) {
        if (bizType == null || bizType.isBlank()) throw new IllegalArgumentException("bizType 不能为空");
        if (bizName == null || bizName.isBlank()) throw new IllegalArgumentException("业务名不能为空");
        this.configId = configId;
        this.bizType = bizType;
        this.bizName = bizName;
        this.ticketPrefix = ticketPrefix == null || ticketPrefix.isBlank() ? "APPR" : ticketPrefix;
        this.enabled = enabled;
        this.remark = remark;
    }

    /** 档位规则。 */
    public static class Tier {
        public double maxAmount = 999999999;
        public List<String> chain = new ArrayList<>();
    }

    /** 更新配置（页面保存）。校验：档位按金额升序、链非空或免审档。 */
    public void update(String bizName, String ticketPrefix, List<Tier> tiers,
                       boolean enabled, String remark, String updatedBy) {
        if (tiers == null || tiers.isEmpty()) {
            throw new IllegalArgumentException("至少一个档位规则");
        }
        // 校验升序
        for (int i = 1; i < tiers.size(); i++) {
            if (tiers.get(i).maxAmount <= tiers.get(i - 1).maxAmount) {
                throw new IllegalArgumentException("档位金额必须严格升序（第 " + (i + 1) + " 档）");
            }
        }
        // 校验链：除免审档（空链）外必须有节点
        for (int i = 0; i < tiers.size(); i++) {
            Tier t = tiers.get(i);
            if (t.chain == null || t.chain.isEmpty()) continue;  // 免审档
            for (String role : t.chain) {
                if (role == null || role.isBlank()) {
                    throw new IllegalArgumentException("第 " + (i + 1) + " 档审批链含空角色");
                }
            }
        }
        this.bizName = bizName;
        this.ticketPrefix = ticketPrefix == null || ticketPrefix.isBlank() ? this.ticketPrefix : ticketPrefix;
        this.tiers = new ArrayList<>(tiers);
        this.enabled = enabled;
        this.remark = remark;
        this.updatedBy = updatedBy;
    }

    /** 金额 → 审批链（首个 maxAmount ≥ amount 的档位；超上限取最高档）。 */
    public List<String> chainOf(BigDecimal amount) {
        if (amount == null) amount = BigDecimal.ZERO;
        for (Tier tier : tiers) {
            if (amount.compareTo(BigDecimal.valueOf(tier.maxAmount)) <= 0) {
                return tier.chain == null ? List.of() : List.copyOf(tier.chain);
            }
        }
        Tier last = tiers.get(tiers.size() - 1);
        return last.chain == null ? List.of() : List.copyOf(last.chain);
    }

    // ===== JSON 序列化 =====

    public String tiersToJson() {
        try {
            return JSON.writeValueAsString(tiers);
        } catch (Exception e) {
            return "[]";
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Tier> tiersFromJson(String json) {
        try {
            List<?> raw = JSON.readValue(json == null ? "[]" : json, List.class);
            List<Tier> result = new ArrayList<>();
            for (Object o : raw) {
                if (o instanceof java.util.Map<?, ?> m) {
                    Tier t = new Tier();
                    Object max = m.get("maxAmount");
                    if (max instanceof Number n) t.maxAmount = n.doubleValue();
                    Object chain = m.get("chain");
                    if (chain instanceof List<?> list) {
                        list.forEach(r -> t.chain.add(String.valueOf(r)));
                    }
                    result.add(t);
                }
            }
            return result;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public String getConfigId() { return configId; }
    public String getBizType() { return bizType; }
    public String getBizName() { return bizName; }
    public String getTicketPrefix() { return ticketPrefix; }
    public List<Tier> getTiers() { return List.copyOf(tiers); }
    public boolean isEnabled() { return enabled; }
    public String getRemark() { return remark; }
    public String getUpdatedBy() { return updatedBy; }

    public void loadTiers(List<Tier> loaded) {
        this.tiers = new ArrayList<>(loaded == null ? List.of() : loaded);
    }
}
