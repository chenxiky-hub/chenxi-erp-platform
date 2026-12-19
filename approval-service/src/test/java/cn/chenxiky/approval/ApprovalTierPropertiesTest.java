package cn.chenxiky.approval;

import cn.chenxiky.approval.config.ApprovalTierProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 业务路由表配置测试：不同业务不同链 + 前缀可配 + 分档匹配 + 兜底。
 */
class ApprovalTierPropertiesTest {

    private ApprovalTierProperties props() {
        ApprovalTierProperties p = new ApprovalTierProperties();
        // 全局兜底
        ApprovalTierProperties.Tier t1 = new ApprovalTierProperties.Tier();
        t1.setMaxAmount(1000); t1.setChain(List.of());
        ApprovalTierProperties.Tier t2 = new ApprovalTierProperties.Tier();
        t2.setMaxAmount(50000); t2.setChain(List.of("manager"));
        ApprovalTierProperties.Tier t3 = new ApprovalTierProperties.Tier();
        t3.setMaxAmount(999999999); t3.setChain(List.of("manager", "director"));
        p.setTiers(List.of(t1, t2, t3));
        p.setTicketPrefix("APPR");

        // PO 业务：阈值与全局不同
        ApprovalTierProperties.Tier po1 = new ApprovalTierProperties.Tier();
        po1.setMaxAmount(2000); po1.setChain(List.of()); po1.setTicketPrefix("APPR-PO");
        ApprovalTierProperties.Tier po2 = new ApprovalTierProperties.Tier();
        po2.setMaxAmount(30000); po2.setChain(List.of("manager")); po2.setTicketPrefix("APPR-PO");
        ApprovalTierProperties.Tier po3 = new ApprovalTierProperties.Tier();
        po3.setMaxAmount(999999999); po3.setChain(List.of("manager", "director")); po3.setTicketPrefix("APPR-PO");
        p.setBiz(Map.of("PO", List.of(po1, po2, po3),
                "PAYMENT", List.of(apply(new ApprovalTierProperties.Tier(), 999999999, List.of("finance", "director"), "APPR-PAY"))));
        return p;
    }

    private ApprovalTierProperties.Tier apply(ApprovalTierProperties.Tier t, double max, List<String> chain, String prefix) {
        t.setMaxAmount(max); t.setChain(chain); t.setTicketPrefix(prefix);
        return t;
    }

    @Test
    void differentBiz_differentChain() {
        ApprovalTierProperties p = props();
        // 同样 8000 元：PO 走 manager 一级；PAYMENT 走 finance+director 双级
        assertEquals(List.of("manager"), p.chainOf("PO", bd("8000")));
        assertEquals(List.of("finance", "director"), p.chainOf("PAYMENT", bd("8000")));
    }

    @Test
    void bizThreshold_overridesGlobal() {
        ApprovalTierProperties p = props();
        // PO 免审线 2000（全局 1000）：1500 在 PO 免审
        assertEquals(List.of(), p.chainOf("PO", bd("1500")));
        // 未配置业务走全局：1500 > 1000 → manager
        assertEquals(List.of("manager"), p.chainOf("UNKNOWN", bd("1500")));
    }

    @Test
    void prefixPerBiz() {
        ApprovalTierProperties p = props();
        assertEquals("APPR-PO", p.prefixOf("PO"));
        assertEquals("APPR-PAY", p.prefixOf("PAYMENT"));
        assertEquals("APPR", p.prefixOf("UNKNOWN"));
    }

    @Test
    void overMaxUsesLastTier() {
        ApprovalTierProperties p = props();
        // 超过最高档 → 取最高档链
        assertEquals(List.of("manager", "director"), p.chainOf("PO", bd("99999999999")));
    }

    private static BigDecimal bd(String v) { return new BigDecimal(v); }
}
