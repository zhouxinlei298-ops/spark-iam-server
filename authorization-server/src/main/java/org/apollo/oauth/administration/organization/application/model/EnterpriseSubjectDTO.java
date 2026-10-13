package org.apollo.oauth.administration.organization.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.*;
import lombok.experimental.Accessors;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.protection.sdk.spring.ProtectedExactCondition;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 企业基本户信息DTO对象
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseSubjectDTO", description = "企业基本户信息DTO对象")
public class EnterpriseSubjectDTO implements Serializable {

    private static final long serialVersionUID = 2028341314090100209L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "基本户账号")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.ENTERPRISE_SUBJECT,
            fieldCode = ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT)
    private String openBankAccount;

    @ApiModelProperty(value = "基本户户名")
    private String openBankAccountName;

    @ApiModelProperty(value = "基本户开户行名称")
    private String openBankName;

    @ApiModelProperty(value = "基本户凭证扫描件")
    private String scanFile;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;


}
