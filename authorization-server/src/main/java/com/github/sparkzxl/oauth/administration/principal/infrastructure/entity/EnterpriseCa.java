package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 企业CA信息表
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_enterprise_ca")
@ApiModel(value = "EnterpriseCa对象", description = "企业CA信息表")
public class EnterpriseCa implements Serializable {

    private static final long serialVersionUID = -6114426356305366403L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("统一社会信用代码")
    @TableField("social_credit_code")
    private String socialCreditCode;

    @ApiModelProperty("企业名称")
    @TableField("enterprise_name")
    private String enterpriseName;

    @ApiModelProperty("CA供应商")
    @TableField("ca_supplier")
    private String caSupplier;

    @ApiModelProperty("CA供应商名称")
    @TableField("ca_supplier_name")
    private String caSupplierName;

    @ApiModelProperty("UKey序列号")
    @TableField("ca_ukey_sn")
    private String caUkeySn;

    @ApiModelProperty("绑定时间")
    @TableField("bind_time")
    private LocalDateTime bindTime;

    @ApiModelProperty("绑定用户ID")
    @TableField("bind_user_id")
    private Long bindUserId;

    @ApiModelProperty("绑定用户账号")
    @TableField("bind_user_account")
    private String bindUserAccount;

    @ApiModelProperty("绑定用户姓名")
    @TableField("bind_user_name")
    private String bindUserName;

    @ApiModelProperty("渠道id")
    @TableField("channel_id")
    private String channelId;

    @ApiModelProperty("CA颁发者")
    @TableField("ca_issuer")
    private String caIssuer;

    @ApiModelProperty("生效时间")
    @TableField("effective_time")
    private LocalDateTime effectiveTime;

    @ApiModelProperty("到期时间")
    @TableField("expiration_time")
    private LocalDateTime expirationTime;

    @ApiModelProperty("CA原始数据")
    @TableField("ca_original_data")
    private String caOriginalData;

    @ApiModelProperty("状态（0：禁用，1：启用）")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    private Boolean isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
