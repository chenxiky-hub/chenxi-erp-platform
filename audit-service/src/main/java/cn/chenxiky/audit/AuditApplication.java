package cn.chenxiky.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 审计域服务入口（第十一个服务，18090）。
 * 审计只读通道：跨域只读视图（ReadonlyViewClient 接口拉数，不进业务库）
 * + append-only 访问留痕（审计者自己的访问也留痕，本人不可删改）
 * + 受控导出（审批→执行，水印+行数落单）。
 * 红线：审计方跨租户可读、一律不可写。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.audit", "cn.chenxiky.common"})
public class AuditApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditApplication.class, args);
    }
}
