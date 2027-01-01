package cn.chenxiky.reverse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 逆向域服务入口（18092）：退货退款 / 换货 / 补发 / 索赔。
 * 链路：建单 → REVERSE 审批链（公共审批域，页面可配）→ 收货（需收货类型）
 * → 退款/补发（按类型分流）→ 关单；scOrderNo 贯穿正向链路可追溯。
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.reverse", "cn.chenxiky.common"})
public class ReverseApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReverseApplication.class, args);
    }
}
