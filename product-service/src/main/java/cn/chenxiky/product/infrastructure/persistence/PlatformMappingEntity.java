package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_platform_mapping")
public class PlatformMappingEntity {
    @TableId
    private String mappingId;
    private String mapType;
    private String platform;
    private String internalKey;
    private String externalKey;
    private String extJson;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PlatformMappingEntity() {}

    public String getMappingId() { return mappingId; }
    public void setMappingId(String v) { this.mappingId = v; }
    public String getMapType() { return mapType; }
    public void setMapType(String v) { this.mapType = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getInternalKey() { return internalKey; }
    public void setInternalKey(String v) { this.internalKey = v; }
    public String getExternalKey() { return externalKey; }
    public void setExternalKey(String v) { this.externalKey = v; }
    public String getExtJson() { return extJson; }
    public void setExtJson(String v) { this.extJson = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
