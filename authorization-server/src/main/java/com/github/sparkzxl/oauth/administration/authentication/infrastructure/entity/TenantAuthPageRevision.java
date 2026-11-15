package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户认证页品牌版本
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_auth_page_revision")
@ApiModel(value = "TenantAuthPageRevision对象", description = "租户认证页品牌版本")
public class TenantAuthPageRevision implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("发布版本")
    @TableField("version")
    private Integer version;

    @ApiModelProperty("发布时采用的Schema版本")
    @TableField("schema_version")
    private String schemaVersion;

    @ApiModelProperty("发布快照JSON；规范化后的不可变配置")
    @TableField("snapshot_json")
    private String snapshotJson;

    @ApiModelProperty("发布人")
    @TableField("published_by")
    private Long publishedBy;

    @ApiModelProperty("发布时间")
    @TableField("published_at")
    private LocalDateTime publishedAt;
}
