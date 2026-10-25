package org.apollo.oauth.administration.principal.application.model;

import com.github.sparkzxl.oss.attachment.UploadFileModel;
import java.util.List;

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
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 企业及资质保存DTO对象
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-03-24 08:38:55
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseAndQualificationSaveDTO", description = "企业及资质保存DTO对象")
public class EnterpriseAndQualificationSaveDTO implements Serializable {

    private static final long serialVersionUID = 187371727455304882L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "办公地址")
    private String officeAddress;

    @ApiModelProperty(value = "省行政区域码")
    private String provinceCode;

    @ApiModelProperty(value = "省行政区域码名称")
    private String provinceName;

    @ApiModelProperty(value = "市行政区域码")
    private String cityCode;

    @ApiModelProperty(value = "市行政区域码名称")
    private String cityName;

    @ApiModelProperty(value = "区行政区码")
    private String areaCode;

    @ApiModelProperty(value = "区行政区名称")
    private String areaName;

    @ApiModelProperty(value = "企业资质集合")
    private String qualificationCollection;

    @ApiModelProperty(value = "注册地址")
    private String registerAddress;

    @ApiModelProperty(value = "注册地区名称")
    private String registerAreaName;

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

    @ApiModelProperty(value = "注册资本", example = "1.00")
    private BigDecimal registeredCapital;

    @ApiModelProperty(value = "成立日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate establishDate;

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

    @ApiModelProperty(value = "营业执照文件附件集合")
    private String businessLicense;

    @ApiModelProperty(value = "企业经营范围")
    private String enterpriseBusinessScope;

    @ApiModelProperty(value = "企业简介")
    private String enterpriseIntroduction;

    @ApiModelProperty(value = "企业注册来源（0.其他，1.潜在承包人，2.潜在供应商，3.竞买人）")
    private Integer enterpriseRansactionType;

    @ApiModelProperty(value = "企业注册来源（0.自身注册，1.工保通，2.第三方，3.品铭）")
    private Integer registerSource;

    @ApiModelProperty(value = "文档: 企业简介")
    private String enterpriseIntegerroduction;

    @ApiModelProperty("资质JSON")
    private String enterpriseQualificationArray;

    @ApiModelProperty("主体角色")
    private String mainRoles;

    @ApiModelProperty("单位性质")
    private String unitProperty;

    @ApiModelProperty("单位类别")
    private String unitCategory;

    @ApiModelProperty("企业联系地址")
    private String contactAddress;

    @ApiModelProperty("营业执照文件")
    private List<UploadFileModel> businessLicenseFile;

}
