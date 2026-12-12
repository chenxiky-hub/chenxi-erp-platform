package cn.chenxiky.procurement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 采购域服务入口。
 * 职责（对齐领域设计）：请购→审批→PO 下单→盖章回传→到货收货→对账；
 * 消费计划域「补货需求」，发布 PO 已下推/已盖章/到货事件给库存与财务域。
 *
 * <p>扫描范围并入 erp-common（统一返回 R 与全局异常处理器）——
 * 否则 BizException 落默认兜底，会被安全链误报 401。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.procurement", "cn.chenxiky.common"})
public class ProcurementApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProcurementApplication.class, args);
    }
}
