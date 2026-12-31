package cn.chenxiky.logistics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 物流域服务入口（第九个域服务，18088）。
 * 物流域：消费履约域已出库（trackingNo 衔接）→ 面单 → 上网 → 运输 → 清关 → 签收；
 * 异常轨迹预警、运费三段（预估/实际/对账）→ 财务域。
 * 不做仓库作业（履约域）——方案红线。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.logistics", "cn.chenxiky.common"})
public class LogisticsApplication {

    public static void main(String[] args) {
        SpringApplication.run(LogisticsApplication.class, args);
    }
}
