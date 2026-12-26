package cn.chenxiky.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 库存域服务入口（第五个域服务，18084）。
 * 库存唯一主权：四口径（可用/在途/占用/锁定）只在本域定义与变更，
 * 跨域只通过事件（outbox）与接口交互——禁止直读（设计红线）。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.inventory", "cn.chenxiky.common"})
public class InventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }
}
