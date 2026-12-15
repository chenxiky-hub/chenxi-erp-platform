package cn.chenxiky.product;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 商品域服务入口（第四个域服务，18082）。
 * 两个限界上下文：
 * - product：商品主数据（建品→立项→核验→可刊登，pdmGoodsCode 唯一身份）
 * - masterdata：跨域共享主数据（店铺 / 平台映射 / 币种）
 *
 * 扫描并入 erp-common（统一 R 与全局异常处理器——procurement 踩过的坑）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.product", "cn.chenxiky.common"})
public class ProductApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductApplication.class, args);
    }
}
