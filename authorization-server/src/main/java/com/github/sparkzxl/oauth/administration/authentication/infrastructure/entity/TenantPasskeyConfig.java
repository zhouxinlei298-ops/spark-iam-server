package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户PasskeyRP配置实体
 * </p>
 * <p>
 * 每个租户一行，是 Passkey 依赖方（RP）配置的唯一来源；平台管理员维护，租户侧只读。
 * {@code rp_id} 与 {@code origins} 由部署可信域派生并逐行落库，避免运行期从 Nacos 读取。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_passkey_config")
@ApiModel(value = "TenantPasskeyConfig对象", description = "租户PasskeyRP配置")
public class TenantPasskeyConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("是否启用（0-禁用，1-启用）")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("WebAuthn RP ID；由部署可信域派生")
    @TableField("rp_id")
    private String rpId;

    @ApiModelProperty("逗号分隔的精确 origin；由部署可信域派生")
    @TableField("origins")
    private String origins;

    @ApiModelProperty("乐观锁版本")
    @Version
    @TableField("version")
    private Integer version;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
