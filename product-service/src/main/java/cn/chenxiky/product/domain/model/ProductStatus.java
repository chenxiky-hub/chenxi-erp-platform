package cn.chenxiky.product.domain.model;

/**
 * 商品状态机（对齐设计文档：建品→配件池评估→立项→核验→可刊登→已上架）：
 *
 * CREATED    已建品（基础档案录入，pdmGoodsCode 已分配）
 * PROJECT    新品立项（配件池评估完成，进入立项项目）
 * VERIFIED   规格核验（质检标准/规格核验通过）
 * LISTABLE   可刊登（下游刊登（集成层 SMC）可取）
 * LISTED     已上架（刊登回传）
 * ARCHIVED   已归档（终态）
 * REJECTED   核验驳回（终态，回到建品重新完善）
 */
public enum ProductStatus {
    CREATED, PROJECT, VERIFIED, LISTABLE, LISTED, ARCHIVED, REJECTED;

    public boolean isTerminal() {
        return this == ARCHIVED || this == REJECTED;
    }

    public static ProductStatus of(String raw) {
        if (raw == null || raw.isBlank()) return CREATED;
        try {
            return ProductStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return CREATED;
        }
    }
}
