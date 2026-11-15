package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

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
 * 社交用户信息
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_social_user")
@ApiModel(value = "SocialUser对象", description = "社交用户信息")
public class SocialUser implements Serializable {

    private static final long serialVersionUID = 804158180028132133L;
    @ApiModelProperty("主键 ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户 ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("社交供应商配置ID")
    @TableField("provider_config_id")
    private Long providerConfigId;

    @ApiModelProperty("供应商目录编码")
    @TableField("provider_code")
    private String providerCode;

    @ApiModelProperty("外部 subject 的 HMAC-SHA256")
    @TableField("provider_subject_hmac")
    private String providerSubjectHmac;

    @ApiModelProperty("HMAC 密钥版本")
    @TableField("subject_hmac_key_version")
    private Integer subjectHmacKeyVersion;

    @ApiModelProperty("加密后的外部 subject")
    @TableField("provider_subject_ciphertext")
    private String providerSubjectCiphertext;

    @ApiModelProperty("标准社交绑定的本地用户 ID")
    @TableField("bound_user_id")
    private Long boundUserId;

    @ApiModelProperty("状态：0-解绑或禁用，1-有效")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("上游用户名")
    @TableField("user_name")
    private String userName;

    @ApiModelProperty("上游昵称")
    @TableField("nick_name")
    private String nickName;

    @ApiModelProperty("上游手机号密文")
    @TableField("mobile")
    private String mobile;

    @ApiModelProperty("上游性别")
    @TableField("gender")
    private String gender;

    @ApiModelProperty("上游头像")
    @TableField("avatar")
    private String avatar;

    @ApiModelProperty("上游位置")
    @TableField("location")
    private String location;

    @ApiModelProperty("上游邮箱密文")
    @TableField("email")
    private String email;

    @ApiModelProperty("profile_snapshot 的 schema 版本")
    @TableField("profile_schema_version")
    private Integer profileSchemaVersion;

    @ApiModelProperty("allowlist 脱敏后的最新 profile 快照 JSON")
    @TableField("profile_snapshot")
    private String profileSnapshot;

    @ApiModelProperty("provider schema 约束的附加资料 JSON，不含原始响应")
    @TableField("additional")
    private String additional;

    @ApiModelProperty("最后一次成功刷新 profile 的时间")
    @TableField("profile_updated_at")
    private LocalDateTime profileUpdatedAt;

    @ApiModelProperty("绑定时间")
    @TableField("bound_at")
    private LocalDateTime boundAt;

    @ApiModelProperty("解绑时间")
    @TableField("unbound_at")
    private LocalDateTime unboundAt;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
