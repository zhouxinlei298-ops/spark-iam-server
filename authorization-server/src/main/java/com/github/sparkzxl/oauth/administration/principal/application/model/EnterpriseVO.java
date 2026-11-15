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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.github.sparkzxl.oss.attachment.RefreshAttachmentUrls;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 企业信息表VO对象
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
@ApiModel(value = "EnterpriseVO", description = "企业信息表VO对象")
@RefreshAttachmentUrls
public class EnterpriseVO implements Serializable {

    private static final long serialVersionUID = -6840334829840240833L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "企业类型")
    private String enterpriseType;

    @ApiModelProperty("企业类型")
    private String enterpriseTypeName;

    @ApiModelProperty("企业标签:(多个竖线分割)")
    private String enterpriseTags;

    @ApiModelProperty("企业标签名称")
    private String enterpriseTagsName;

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

    @ApiModelProperty("省行政区域名称")
    private String provinceName;

    @ApiModelProperty(value = "市行政区域码")
    private String cityCode;

    @ApiModelProperty("市行政区域名称")
    private String cityName;

    @ApiModelProperty(value = "区行政区域码")
    private String areaCode;

    @ApiModelProperty("区行政区域名称")
    private String areaName;

    @ApiModelProperty(value = "企业注册区域")
    private String registerAreaName;

    @ApiModelProperty("注册地址")
    private String registerAddress;

    @ApiModelProperty(value = "法定代表人")
    private String legalPersonName;

    @ApiModelProperty(value = "法定代表人身份证号码")
    private String legalPersonIdNumber;

    @ApiModelProperty(value = "法定代表人联系电话")
    private String legalPersonPhone;

    @ApiModelProperty(value = "联系人姓名")
    private String contactName;

    @ApiModelProperty(value = "联系人手机号")
    private String contactPhone;

    @ApiModelProperty(value = "联系人邮箱")
    private String contactEmail;

    @ApiModelProperty("企业联系地址")
    private String contactAddress;

    @ApiModelProperty(value = "注册资本", example = "1.00")
    private BigDecimal registeredCapital;

    @ApiModelProperty(value = "成立日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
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

    @ApiModelProperty(value = "营业执照时间范围")
    private List<String> businessLicenseDateList;

    @ApiModelProperty(value = "营业执照文件")
    private List<UploadFileModel> businessLicenseFile;

    @ApiModelProperty("经办人授权书")
    private List<UploadFileModel> agentAuthorizationFile;

    @ApiModelProperty(value = "企业注册来源（0.系统注册，n.其他系统注册）")
    private Integer registerSource;

    @ApiModelProperty("企业注册来源名称")
    private String registerSourceName;

    @ApiModelProperty("企业信用分")
    private Integer integrityScore;

    @ApiModelProperty("综合评分")
    private BigDecimal totalScore;

    @ApiModelProperty(value = "状态（0：禁用，1：启用）")
    private Boolean status;

    @ApiModelProperty(value = "状态名称")
    private String statusName;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return status ? "启用" : "禁用";
    }
}
