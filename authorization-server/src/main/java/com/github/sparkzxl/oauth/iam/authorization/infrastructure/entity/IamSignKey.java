package com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity;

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
 * IAM签名密钥
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-15 17:11:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_sign_key")
@ApiModel(value = "IamSignKey对象", description = "IAM签名密钥")
public class IamSignKey implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("稳定的授权服务器发行方")
    @TableField("issuer")
    private String issuer;

    @ApiModelProperty("JWK kid")
    @TableField("key_id")
    private String keyId;

    @ApiModelProperty("JWK kty，例如 RSA 或 EC")
    @TableField("key_type")
    private String keyType;

    @ApiModelProperty("JWS alg，例如 RS256")
    @TableField("algorithm")
    private String algorithm;

    @ApiModelProperty("PUBLISHED | ACTIVE | RETIRED | REVOKED")
    @TableField("state")
    private String state;

    @ApiModelProperty("仅 ACTIVE 时为 ACTIVE，用于唯一活动密钥约束")
    @TableField("active_key_marker")
    private String activeKeyMarker;

    @ApiModelProperty("私钥文件绝对路径，禁止 classpath")
    @TableField("private_key_location")
    private String privateKeyLocation;

    @ApiModelProperty("私钥文件内容 SHA-256 摘要")
    @TableField("content_sha256")
    private String contentSha256;

    @ApiModelProperty("状态切换乐观锁版本")
    @TableField("state_version")
    private Integer stateVersion;

    @ApiModelProperty("预发布时间")
    @TableField("published_at")
    private LocalDateTime publishedAt;

    @ApiModelProperty("激活时间")
    @TableField("activated_at")
    private LocalDateTime activatedAt;

    @ApiModelProperty("退役时间")
    @TableField("retired_at")
    private LocalDateTime retiredAt;

    @ApiModelProperty("撤销时间")
    @TableField("revoked_at")
    private LocalDateTime revokedAt;

    @ApiModelProperty("元数据创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("最后状态变更时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
