package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 社交供应商配置VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "SocialProviderConfigVO", description = "社交供应商配置VO对象")
public class SocialProviderConfigVO implements Serializable {

    private static final long serialVersionUID = -4771664690253979953L;
    @ApiModelProperty(value = "主键 ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "对 IAM 暴露的稳定供应商配置 ID")
    private String publicId;

    @ApiModelProperty(value = "租户 ID")
    private String tenantId;

    @ApiModelProperty(value = "供应商目录 ID", example = "1")
    private Long providerId;

    @ApiModelProperty(value = "租户内供应商配置编码")
    private String configCode;

    @ApiModelProperty(value = "供应商配置展示名称覆盖")
    private String displayName;

    @ApiModelProperty(value = "登录入口展示排序", example = "1")
    private Integer displayOrder;

    @ApiModelProperty(value = "入口模式：SELECT、DEFAULT、AUTO_REDIRECT；每租户至多一个 AUTO_REDIRECT")
    private String entryMode;

    @ApiModelProperty(value = "REQUIRE_EXISTING、SELF_SERVICE_BIND、AUTO_REGISTER")
    private String bindingPolicy;

    @ApiModelProperty(value = "第三方客户端 ID")
    private String clientId;

    @ApiModelProperty(value = "PENDING_IMPORT、READY、ROTATING")
    private String secretState;

    @ApiModelProperty(value = "是否已写入客户端密钥")
    private Boolean hasSecret;

    @ApiModelProperty(value = "密钥写入或轮换版本，仅用于状态展示")
    private Long secretVersion;

    @ApiModelProperty(value = "最近一次密钥写入或轮换时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime secretUpdatedAt;

    @ApiModelProperty(value = "由授权服务器 issuer 固定派生的社交登录回调地址")
    private String callbackUri;

    @ApiModelProperty(value = "供应商配置允许的 scope，空格分隔")
    private String allowedScopes;

    @ApiModelProperty(value = "受 schema 校验的适配器 JSON 设置")
    private String adapterSettings;

    @ApiModelProperty(value = "状态：0-禁用，1-启用")
    private Boolean status;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "创建人", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人", example = "1")
    private Long updatedBy;


}
