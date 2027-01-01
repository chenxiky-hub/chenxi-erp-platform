package cn.chenxiky.fulfillment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 履约域服务入口（第八个域服务，18087）。
 * 履约域：订单已支付 → 占用库存 → 出库单 → 拣货 → 标发 → 已出库事件（trackingNo）。
 * 与物流域以 trackingNo 分界（方案红线：不选物流商/不算运费/不管轨迹）。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.fulfillment", "cn.chenxiky.common"})
@EnableScheduling
public class FulfillmentApplication {

    public static void main(String[] args) {
        SpringApplication.run(FulfillmentApplication.class, args);
    }
}
