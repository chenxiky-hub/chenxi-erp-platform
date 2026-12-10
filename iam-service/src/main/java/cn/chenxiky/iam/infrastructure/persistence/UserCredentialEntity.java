package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 账号密码凭证表 PO。 */
@TableName("sc_cxky_user_credential")
public class UserCredentialEntity {
    @TableId
    private String identityId;
    private String username;
    private String passwordHash;
    private Boolean enabled;
    private LocalDateTime updatedAt;

    public UserCredentialEntity() {}

    public UserCredentialEntity(String identityId, String username, String passwordHash,
                                Boolean enabled, LocalDateTime updatedAt) {
        this.identityId = identityId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.updatedAt = updatedAt;
    }

    public String getIdentityId() { return identityId; }
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
