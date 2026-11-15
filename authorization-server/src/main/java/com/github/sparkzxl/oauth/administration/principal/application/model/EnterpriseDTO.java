package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.protection.sdk.spring.ProtectedExactCondition;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 企业信息表DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseDTO", description = "企业信息表DTO对象")
public class EnterpriseDTO implements Serializable {

    private static final long serialVersionUID = -6262614675909497225L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty("统一社会信用代码集合")
    private List<String> socialCreditCodeList;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "企业类型")
    private String enterpriseType;

    @ApiModelProperty("企业标签:(多个竖线分割)")
    private String enterpriseTags;

    @ApiModelProperty("主体角色")
    private String mainRoles;

    @ApiModelProperty("单位性质")
    private String unitProperty;

    @ApiModelProperty("单位类别")
    private String unitCategory;

    @ApiModelProperty(value = "行业类型")
    private String industryType;

    @ApiModelProperty(value = "办公地址")
    private String officeAddress;

    @ApiModelProperty(value = "省行政区域码")
    private String provinceCode;

    @ApiModelProperty(value = "市行政区域码")
    private String cityCode;

    @ApiModelProperty(value = "区行政区域码")
    private String areaCode;

    @ApiModelProperty(value = "注册地址")
    private String registerAddress;

    @ApiModelProperty(value = "法定代表人")
    private String legalPersonName;

    @ApiModelProperty(value = "法定代表人身份证号码")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.ENTERPRISE, fieldCode = ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_ID_NUMBER)
    private String legalPersonIdNumber;

    @ApiModelProperty(value = "法定代表人联系电话")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.ENTERPRISE, fieldCode = ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_PHONE)
    private String legalPersonPhone;

    @ApiModelProperty(value = "联系人姓名")
    private String contactName;

    @ApiModelProperty(value = "联系人手机号")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.ENTERPRISE, fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE)
    private String contactPhone;

    @ApiModelProperty(value = "联系人邮箱")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.ENTERPRISE, fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL)
    private String contactEmail;

    @ApiModelProperty("企业联系地址")
    private String contactAddress;

    @ApiModelProperty(value = "注册资本", example = "1.00")
    private BigDecimal registeredCapital;

    @ApiModelProperty(value = "成立日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate establishDate;

    @ApiModelProperty(value = "企业经营范围")
    private String enterpriseBusinessScope;

    @ApiModelProperty(value = "企业简介")
    private String enterpriseIntroduction;

    @ApiModelProperty(value = "营业执照开始时间")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate businessLicenseStartDate;

    @ApiModelProperty(value = "营业执照结束时间")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate businessLicenseEndDate;

    @ApiModelProperty(value = "营业执照文件")
    private List<UploadFileModel> businessLicenseFile;

    @ApiModelProperty("经办人授权书")
    private List<UploadFileModel> agentAuthorizationFile;

    @ApiModelProperty("企业信用分")
    private Integer integrityScore;

    @ApiModelProperty("综合评分")
    private BigDecimal totalScore;

    @ApiModelProperty("企业信用分开始")
    private Integer integrityScoreStart;

    @ApiModelProperty("企业信用分结束")
    private Integer integrityScoreEnd;

    @ApiModelProperty(value = "企业注册来源（0.系统注册，n.其他系统注册）")
    private Integer registerSource;

    @ApiModelProperty(value = "状态（0：禁用，1：启用）")
    private Boolean status;

    @ApiModelProperty(value = "指定查询日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate queryDate;

}
