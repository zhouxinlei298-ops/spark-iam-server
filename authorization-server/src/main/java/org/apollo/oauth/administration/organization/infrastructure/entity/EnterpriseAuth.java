package org.apollo.oauth.administration.organization.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.echo.EchoField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.apollo.oauth.administration.shared.domain.constant.EchoConstant;

/**
 * <p>
 * 企业认证信息
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_enterprise_auth")
@ApiModel(value = "EnterpriseAuth对象", description = "企业认证信息")
public class EnterpriseAuth implements Serializable {

    private static final long serialVersionUID = 3723599337960768585L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("统一社会信用代码")
    @TableField("social_credit_code")
    private String socialCreditCode;

    @ApiModelProperty("企业名称")
    @TableField("enterprise_name")
    private String enterpriseName;

    @ApiModelProperty("企业类型")
    @TableField("enterprise_type")
    private String enterpriseType;

    @ApiModelProperty("企业类型名称")
    @TableField(exist = false)
    private String enterpriseTypeName;

    @ApiModelProperty("认证方式：0-人工认证，1-CA认证")
    @TableField("auth_type")
    @EchoField(ref = "authTypeName", api = EchoConstant.DICT_BEAN_NAME, dictType = "authType")
    private Integer authType;

    @ApiModelProperty("认证方式名称")
    @TableField(exist = false)
    private String authTypeName;

    @ApiModelProperty("省行政区域码")
    @TableField("province_code")
    @EchoField(ref = "provinceCodeName", api = EchoConstant.AREA_BEAN_NAME)
    private String provinceCode;

    @ApiModelProperty("省行政区域码名称")
    @TableField(exist = false)
    private String provinceCodeName;

    @ApiModelProperty("市行政区域码")
    @TableField("city_code")
    @EchoField(ref = "cityCodeName", api = EchoConstant.AREA_BEAN_NAME)
    private String cityCode;

    @ApiModelProperty("市行政区域码名称")
    @TableField(exist = false)
    private String cityCodeName;

    @ApiModelProperty("区行政区域码")
    @TableField("area_code")
    @EchoField(ref = "areaCodeName", api = EchoConstant.AREA_BEAN_NAME)
    private String areaCode;

    @ApiModelProperty("区行政区域码名称")
    @TableField(exist = false)
    private String areaCodeName;

    @ApiModelProperty("注册地址")
    @TableField("register_address")
    private String registerAddress;

    @ApiModelProperty("法定代表人")
    @TableField("legal_person_name")
    private String legalPersonName;

    @ApiModelProperty("成立日期")
    @TableField("establish_date")
    private LocalDate establishDate;

    @ApiModelProperty("营业执照文件")
    @TableField("business_license_file")
    private String businessLicenseFile;

    @ApiModelProperty("经办人授权书")
    @TableField("agent_authorization_file")
    private String agentAuthorizationFile;

    @ApiModelProperty("申请人名称")
    @TableField("apply_user_name")
    private String applyUserName;

    @ApiModelProperty("申请人手机号")
    @TableField("apply_user_phone")
    private String applyUserPhone;

    @ApiModelProperty("账号ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty(value = "账号")
    private String username;

    @ApiModelProperty("账号名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("认证通过状态（0：未通过，1：通过）")
    @TableField("apply_pass")
    private Boolean applyPass;

    @ApiModelProperty("认证结果")
    @TableField("apply_result")
    @EchoField(ref = "applyResultName", api = EchoConstant.DICT_BEAN_NAME, dictType = "enterpriseApplyResult")
    private Integer applyResult;

    @ApiModelProperty("认证结果名称")
    @TableField(exist = false)
    private String applyResultName;

    @ApiModelProperty("认证失败原因")
    @TableField("apply_fail_reason")
    private String applyFailReason;

    @ApiModelProperty("认证通过时间")
    @TableField("pass_time")
    private LocalDateTime passTime;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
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

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
}
