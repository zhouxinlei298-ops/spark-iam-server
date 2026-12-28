package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;
import com.github.sparkzxl.protection.sdk.mapping.PreserveMaskedRoundTrip;

/**
 * <p>
 * 企业信息表
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_enterprise")
@ApiModel(value = "Enterprise对象", description = "企业信息表")
public class Enterprise implements Serializable {

    private static final long serialVersionUID = -2491791225480361164L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("统一社会信用代码")
    @TableField("social_credit_code")
    private String socialCreditCode;

    @ApiModelProperty("企业名称")
    @TableField(value = "enterprise_name", condition = SqlCondition.LIKE)
    private String enterpriseName;

    @ApiModelProperty("企业类型")
    @TableField(value = "enterprise_type", condition = SqlCondition.LIKE)
    private String enterpriseType;

    @ApiModelProperty("企业类型")
    @TableField(exist = false)
    private String enterpriseTypeName;

    @ApiModelProperty("企业标签:(多个竖线分割)")
    @TableField(value = "enterprise_tags", condition = SqlCondition.LIKE)
    private String enterpriseTags;

    @ApiModelProperty("企业标签名称")
    @TableField(exist = false)
    private String enterpriseTagsName;

    @ApiModelProperty("主体角色")
    @TableField(value = "main_roles", condition = SqlCondition.LIKE)
    private String mainRoles;

    @ApiModelProperty("单位性质")
    @TableField(value = "unit_property")
    private String unitProperty;

    @ApiModelProperty("单位类别")
    @TableField(value = "unit_category")
    private String unitCategory;

    @ApiModelProperty("行业类型")
    @TableField("industry_type")
    private String industryType;

    @ApiModelProperty("办公地址")
    @TableField("office_address")
    private String officeAddress;

    @ApiModelProperty("省行政区域码")
    @TableField("province_code")
    @EnrichField(ref = "provinceName", loader = EnrichConstant.AREA_BEAN_NAME)
    private String provinceCode;

    @ApiModelProperty("省行政区域名称")
    @TableField(exist = false)
    private String provinceName;

    @ApiModelProperty("市行政区域码")
    @TableField("city_code")
    @EnrichField(ref = "cityName", loader = EnrichConstant.AREA_BEAN_NAME)
    private String cityCode;

    @ApiModelProperty("市行政区域名称")
    @TableField(exist = false)
    private String cityName;

    @ApiModelProperty("区行政区域码")
    @TableField("area_code")
    @EnrichField(ref = "areaName", loader = EnrichConstant.AREA_BEAN_NAME)
    private String areaCode;

    @ApiModelProperty("区行政区域名称")
    @TableField(exist = false)
    private String areaName;

    @ApiModelProperty("注册地址")
    @TableField("register_address")
    private String registerAddress;

    @ApiModelProperty("法定代表人")
    @TableField("legal_person_name")
    private String legalPersonName;

    @ApiModelProperty("法定代表人身份证号码")
    @PreserveMaskedRoundTrip
    @TableField(value = "legal_person_id_number", updateStrategy = FieldStrategy.NOT_NULL)
    private String legalPersonIdNumber;

    @ApiModelProperty("法定代表人联系电话")
    @PreserveMaskedRoundTrip
    @TableField(value = "legal_person_phone", updateStrategy = FieldStrategy.NOT_NULL)
    private String legalPersonPhone;

    @ApiModelProperty("联系人姓名")
    @TableField("contact_name")
    private String contactName;

    @ApiModelProperty("联系人手机号")
    @PreserveMaskedRoundTrip
    @TableField(value = "contact_phone", updateStrategy = FieldStrategy.NOT_NULL)
    private String contactPhone;

    @ApiModelProperty("联系人邮箱")
    @PreserveMaskedRoundTrip
    @TableField(value = "contact_email", updateStrategy = FieldStrategy.NOT_NULL)
    private String contactEmail;

    @ApiModelProperty("企业联系地址")
    @TableField("contact_address")
    private String contactAddress;

    @ApiModelProperty("注册资本")
    @TableField("registered_capital")
    private BigDecimal registeredCapital;

    @ApiModelProperty("成立日期")
    @TableField("establish_date")
    private LocalDate establishDate;

    @ApiModelProperty("企业经营范围")
    @TableField("enterprise_business_scope")
    private String enterpriseBusinessScope;

    @ApiModelProperty("企业简介")
    @TableField("enterprise_introduction")
    private String enterpriseIntroduction;

    @ApiModelProperty("营业执照开始时间")
    @TableField("business_license_start_date")
    private LocalDate businessLicenseStartDate;

    @ApiModelProperty("营业执照结束时间")
    @TableField("business_license_end_date")
    private LocalDate businessLicenseEndDate;

    @ApiModelProperty("营业执照文件")
    @TableField("business_license_file")
    private String businessLicenseFile;

    @ApiModelProperty("经办人授权书")
    @TableField("agent_authorization_file")
    private String agentAuthorizationFile;

    @ApiModelProperty("企业注册来源（0.系统注册，n.其他系统注册）")
    @TableField("register_source")
    @EnrichField(ref = "registerSourceName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "registerSource")
    private Integer registerSource;

    @ApiModelProperty("企业注册来源名称")
    @TableField(exist = false)
    private String registerSourceName;

    @ApiModelProperty("企业信用分")
    @TableField("integrity_score")
    private Integer integrityScore;

    @ApiModelProperty("综合评分")
    @TableField("total_score")
    private BigDecimal totalScore;

    @ApiModelProperty("状态（0：禁用，1：启用）")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
}
