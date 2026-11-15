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
 * 社交供应商密钥审计保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "SocialProviderSecretAuditSaveDTO", description = "社交供应商密钥审计保存对象")
public class SocialProviderSecretAuditSaveDTO implements Serializable {

    private static final long serialVersionUID = -6612903213721808162L;
    @ApiModelProperty(value = "主键 ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "供应商配置 ID", example = "1")
    private Long providerConfigId;

    @ApiModelProperty(value = "密钥写入操作者", example = "1")
    private Long operatorUserId;

    @ApiModelProperty(value = "密钥写入操作者姓名")
    private String operatorUserName;

    @ApiModelProperty(value = "WRITE 或 ROTATE")
    private String operation;

    @ApiModelProperty(value = "密钥引用的 SHA-256 摘要")
    private String referenceDigest;


}
