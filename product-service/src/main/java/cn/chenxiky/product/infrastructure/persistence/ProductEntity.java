package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_product")
public class ProductEntity {
    @TableId
    private String productId;
    private String pdmGoodsCode;
    private String name;
    private String category;
    private String attributes;   // JSON
    private String qcStandard;
    private String uom;
    private String status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ProductEntity() {}

    public String getProductId() { return productId; }
    public void setProductId(String v) { this.productId = v; }
    public String getPdmGoodsCode() { return pdmGoodsCode; }
    public void setPdmGoodsCode(String v) { this.pdmGoodsCode = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public String getAttributes() { return attributes; }
    public void setAttributes(String v) { this.attributes = v; }
    public String getQcStandard() { return qcStandard; }
    public void setQcStandard(String v) { this.qcStandard = v; }
    public String getUom() { return uom; }
    public void setUom(String v) { this.uom = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
