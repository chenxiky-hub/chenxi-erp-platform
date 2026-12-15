package cn.chenxiky.product.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.product.domain.event.ProductListableEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Product 商品聚合根：pdmGoodsCode 是全局唯一身份（跨系统对账主键）。
 *
 * <p>聚合不变式：
 * - pdmGoodsCode 建品后不可变
 * - 状态机守卫：核验通过才可刊登；驳回后回 CREATED 重新完善
 * - 属性变更发布事件推给刊登与库存（设计文档口径）
 */
public class Product extends AggregateRoot<String> {

    private final String productId;
    private final String pdmGoodsCode;      // 全局唯一身份
    private String name;
    private String category;                // 类目
    private final Map<String, String> attributes = new LinkedHashMap<>();  // 属性体系（key-value）
    private String qcStandard;              // 质检标准（采购域提供口径）
    private String uom;                     // 计量单位
    private ProductStatus status;
    private String remark;

    public Product(String productId, String pdmGoodsCode, String name,
                   String category, String uom, String remark) {
        if (pdmGoodsCode == null || pdmGoodsCode.isBlank()) {
            throw new IllegalArgumentException("pdmGoodsCode 不能为空（商品唯一身份）");
        }
        if (name == null || name.isBlank()) throw new IllegalArgumentException("商品名不能为空");
        this.productId = productId;
        this.pdmGoodsCode = pdmGoodsCode;
        this.name = name;
        this.category = category;
        this.uom = uom == null || uom.isBlank() ? "PCS" : uom;
        this.remark = remark;
        this.status = ProductStatus.CREATED;
    }

    @Override
    public String id() { return productId; }

    /** 建品态设置属性（属性体系）。 */
    public void putAttribute(String key, String value) {
        if (status != ProductStatus.CREATED && status != ProductStatus.PROJECT) {
            throw new IllegalStateException("当前状态 " + status + " 不可改属性");
        }
        if (key == null || key.isBlank()) throw new IllegalArgumentException("属性键不能为空");
        attributes.put(key, value == null ? "" : value);
    }

    /** 设置质检标准（采购/设计域提供口径，核验依据）。 */
    public void setQcStandard(String qcStandard) {
        if (status != ProductStatus.CREATED && status != ProductStatus.PROJECT) {
            throw new IllegalStateException("当前状态 " + status + " 不可改质检标准");
        }
        this.qcStandard = qcStandard;
    }

    /** 新品立项（配件池评估完成）。 */
    public void startProject() {
        if (status != ProductStatus.CREATED) {
            throw notAllowed("立项", ProductStatus.CREATED);
        }
        this.status = ProductStatus.PROJECT;
    }

    /** 规格核验（通过/驳回）。 */
    public void verify(boolean pass) {
        if (status != ProductStatus.PROJECT) throw notAllowed("核验", ProductStatus.PROJECT);
        this.status = pass ? ProductStatus.VERIFIED : ProductStatus.REJECTED;
    }

    /** 标记可刊登。发布 ProductListableEvent → 刊登（集成层）可取。 */
    public void markListable() {
        if (status != ProductStatus.VERIFIED) throw notAllowed("标记可刊登", ProductStatus.VERIFIED);
        this.status = ProductStatus.LISTABLE;
        registerEvent(new ProductListableEvent(DomainEvent.meta(), productId, pdmGoodsCode,
                name, Instant.now()));
    }

    /** 驳回后重新完善（回建品态）。 */
    public void reopen() {
        if (status != ProductStatus.REJECTED) {
            throw new IllegalStateException("只有核验驳回的商品可重新完善");
        }
        this.status = ProductStatus.CREATED;
    }

    /** 上架回传（刊登系统回写）。 */
    public void markListed() {
        if (status != ProductStatus.LISTABLE) throw notAllowed("上架", ProductStatus.LISTABLE);
        this.status = ProductStatus.LISTED;
    }

    public void archive() {
        if (status.isTerminal()) {
            throw new IllegalStateException("终态不可再流转");
        }
        this.status = ProductStatus.ARCHIVED;
    }

    public String getProductId() { return productId; }
    public String getPdmGoodsCode() { return pdmGoodsCode; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public Map<String, String> getAttributes() { return Map.copyOf(attributes); }
    public String getQcStandard() { return qcStandard; }
    public String getUom() { return uom; }
    public ProductStatus getStatus() { return status; }
    public String getRemark() { return remark; }

    // ===== 仓储重建 =====
    public void loadStatus(ProductStatus s) { this.status = s; }
    public void loadAttributes(Map<String, String> loaded) {
        this.attributes.clear();
        if (loaded != null) this.attributes.putAll(loaded);
    }
    public void loadQcStandard(String v) { this.qcStandard = v; }
    public void loadName(String v) { if (v != null) this.name = v; }
    public void loadCategory(String v) { this.category = v; }
    public void loadRemark(String v) { this.remark = v; }

    private IllegalStateException notAllowed(String action, ProductStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }
}
