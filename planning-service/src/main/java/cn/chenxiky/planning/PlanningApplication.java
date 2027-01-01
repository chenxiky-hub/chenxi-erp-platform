package cn.chenxiky.planning;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 计划域服务入口（第六个域服务，18085）。
 * 计划域：决定"该备多少货、什么时候下单"——
 * 需求预测（加权销量×系数）+ z 值补货 + OTB 预算卡控 + 备货需求多节点审批
 * → 发布补货需求事件 → 采购域下推 PO。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.planning", "cn.chenxiky.common"})
@EnableScheduling
public class PlanningApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlanningApplication.class, args);
    }
}
