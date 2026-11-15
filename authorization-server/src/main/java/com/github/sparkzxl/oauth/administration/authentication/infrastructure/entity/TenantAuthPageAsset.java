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
 * 租户认证页受控资产
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_auth_page_asset")
@ApiModel(value = "TenantAuthPageAsset对象", description = "租户认证页受控资产")
public class TenantAuthPageAsset implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("上传租户")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("LOGO/BACKGROUND")
    @TableField("asset_type")
    private String assetType;

    @ApiModelProperty("仅 image/png,image/jpeg,image/webp")
    @TableField("mime_type")
    private String mimeType;

    @ApiModelProperty("最大 2097152")
    @TableField("content_length")
    private Long contentLength;

    @ApiModelProperty("内容 SHA-256")
    @TableField("sha256")
    private String sha256;

    @ApiModelProperty("认证页同源二进制内容")
    @TableField("content")
    private byte[] content;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;
}
