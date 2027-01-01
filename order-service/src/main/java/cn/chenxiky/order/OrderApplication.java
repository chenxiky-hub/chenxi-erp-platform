package cn.chenxiky.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 交易域服务入口（第七个域服务，18086）。
 * 交易域：多平台订单接入 + scOrderNo 统一订单主表（OMS 现状缺失，本域补上）
 * + 清洗（脏单/拆单/合单）+ 状态机 + 订单事件 → 履约/库存/财务域订阅。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.order", "cn.chenxiky.common"})
@EnableScheduling
public class OrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
