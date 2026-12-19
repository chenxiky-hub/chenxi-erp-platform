package cn.chenxiky.approval.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 审批金额分档配置（application.yml approval.tiers）。
 * @Value 不支持 YAML 列表 → 用 ConfigurationProperties。
 */
@Component
@ConfigurationProperties(prefix = "approval")
public class ApprovalTierProperties {

    private List<Tier> tiers = new ArrayList<>();

    public List<Tier> getTiers() { return tiers; }
    public void setTiers(List<Tier> tiers) { this.tiers = tiers; }

    public static class Tier {
        private double maxAmount = 999999999;
        private List<String> chain = new ArrayList<>();

        public double getMaxAmount() { return maxAmount; }
        public void setMaxAmount(double v) { this.maxAmount = v; }
        public List<String> getChain() { return chain; }
        public void setChain(List<String> chain) { this.chain = chain; }
    }
}
