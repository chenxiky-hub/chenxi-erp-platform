package cn.chenxiky.finance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 财务域服务入口（第十个域服务，18089）。
 * 财务域：多平台账单接入 → scOrderNo 三单核对（订单/账单/物流费）
 * → 差异归类 → 实际毛利 → 付款。
 * 红线：禁止跨库直读 IFS/warehouse（方案 D1 最硬耦合——统一走接口拉数）。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.finance", "cn.chenxiky.common"})
public class FinanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinanceApplication.class, args);
    }
}
