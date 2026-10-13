package org.apollo.oauth.protection.projection.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护字段值。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_value")
public class ProtectedFieldValue implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("tenant_id")
    private String tenantId;

    @TableField("owner_type")
    private String ownerType;

    @TableField("owner_id")
    private Long ownerId;

    @TableField("field_code")
    private String fieldCode;

    @TableField("provider_id")
    private String providerId;

    @TableField("provider_version")
    private String providerVersion;

    @TableField("key_version")
    private Integer keyVersion;

    @TableField("index_key_version")
    private Integer indexKeyVersion;

    @TableField("profile_version")
    private Integer profileVersion;

    @TableField("eq_idx")
    private String eqIdx;

    @TableField("masked_value")
    private String maskedValue;

    @Version
    @TableField("version")
    private Integer version;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
