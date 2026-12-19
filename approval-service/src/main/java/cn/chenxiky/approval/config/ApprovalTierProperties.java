package cn.chenxiky.approval.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批配置（application.yml approval.*）——业务路由表模型：
 *
 * <p>① 每个业务类型（bizType）独立一套分档规则（default 兜底）：
 * 不同业务不同审批链（PO 走主管+总监，REQUISITION 走计划主管，PAYMENT 走财务…）。
 *
 * <p>② 每档：金额上限 + 审批链（节点角色序列）+ 审批号前缀（前缀可配，
 * 按业务生成 APPR-PO-xxx / APPR-REQ-xxx / APPR-PAY-xxx）。
 *
 * <p>金额分档匹配：取该业务规则里首个 maxAmount ≥ 提交金额的档位。
 */
@Component
@ConfigurationProperties(prefix = "approval")
public class ApprovalTierProperties {

    /** 业务路由表：bizType → 分档规则列表。 */
    private Map<String, List<Tier>> biz = new LinkedHashMap<>();

    /** 全局兜底分档（业务未配置时用）。 */
    private List<Tier> tiers = new ArrayList<>();

    /** 全局默认前缀（业务未配置前缀时用）。 */
    private String ticketPrefix = "APPR";

    public Map<String, List<Tier>> getBiz() { return biz; }
    public void setBiz(Map<String, List<Tier>> biz) { this.biz = biz; }
    public List<Tier> getTiers() { return tiers; }
    public void setTiers(List<Tier> tiers) { this.tiers = tiers; }
    public String getTicketPrefix() { return ticketPrefix; }
    public void setTicketPrefix(String v) { this.ticketPrefix = v; }

    /** 取业务对应的分档规则（无则用全局兜底）。 */
    public List<Tier> rulesOf(String bizType) {
        if (bizType != null && biz.containsKey(bizType)) {
            return biz.get(bizType);
        }
        return tiers;
    }

    /** 取业务审批号前缀（无则全局默认）。 */
    public String prefixOf(String bizType) {
        List<Tier> rules = biz.get(bizType);
        if (rules != null && !rules.isEmpty() && rules.get(0).getTicketPrefix() != null) {
            return rules.get(0).getTicketPrefix();
        }
        return ticketPrefix;
    }

    /**
     * 分档解析：金额 → 审批链（首个 maxAmount ≥ amount 的档位）。
     * 空链 = 免审。
     */
    public List<String> chainOf(String bizType, java.math.BigDecimal amount) {
        if (amount == null) amount = java.math.BigDecimal.ZERO;
        for (Tier tier : rulesOf(bizType)) {
            if (amount.compareTo(java.math.BigDecimal.valueOf(tier.getMaxAmount())) <= 0) {
                return tier.getChain();
            }
        }
        // 超出最高档：取最高档的链（最后一条）
        List<Tier> rules = rulesOf(bizType);
        return rules.isEmpty() ? List.of() : rules.get(rules.size() - 1).getChain();
    }

    public static class Tier {
        private double maxAmount = 999999999;
        private List<String> chain = new ArrayList<>();
        private String ticketPrefix;   // 按业务可配的审批号前缀

        public double getMaxAmount() { return maxAmount; }
        public void setMaxAmount(double v) { this.maxAmount = v; }
        public List<String> getChain() { return chain; }
        public void setChain(List<String> chain) { this.chain = chain; }
        public String getTicketPrefix() { return ticketPrefix; }
        public void setTicketPrefix(String v) { this.ticketPrefix = v; }
    }
}
