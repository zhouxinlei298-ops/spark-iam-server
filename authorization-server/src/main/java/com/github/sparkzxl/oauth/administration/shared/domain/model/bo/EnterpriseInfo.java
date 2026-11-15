package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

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
@ApiModel(value = "Enterprise对象", description = "企业信息表")
public class EnterpriseInfo implements Serializable {

    private static final long serialVersionUID = -167510482315436034L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty("企业名称")
    private String enterpriseName;

    @ApiModelProperty("企业类型")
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


    @ApiModelProperty("行业类型")
    private String industryType;

    @ApiModelProperty("办公地址")
    private String officeAddress;

    @ApiModelProperty("省行政区域码")
    private String provinceCode;

    @ApiModelProperty("省行政区域名称")
    private String provinceName;

    @ApiModelProperty("市行政区域码")
    private String cityCode;

    @ApiModelProperty("市行政区域名称")
    private String cityName;

    @ApiModelProperty("区行政区域码")
    private String areaCode;

    @ApiModelProperty("区行政区域名称")
    private String areaName;

    @ApiModelProperty("注册地址")
    private String registerAddress;

    @ApiModelProperty("法定代表人")
    private String legalPersonName;

    @ApiModelProperty("法定代表人身份证号码")
    private String legalPersonIdNumber;

    @ApiModelProperty("法定代表人联系电话")
    private String legalPersonPhone;

    @ApiModelProperty("联系人姓名")
    private String contactName;

    @ApiModelProperty("联系人手机号")
    private String contactPhone;

    @ApiModelProperty("联系人邮箱")
    private String contactEmail;

    @ApiModelProperty("企业联系地址")
    private String contactAddress;

    @ApiModelProperty("注册资本")
    private BigDecimal registeredCapital;

    @ApiModelProperty("成立日期")
    private LocalDate establishDate;

    @ApiModelProperty("企业经营范围")
    private String enterpriseBusinessScope;

    @ApiModelProperty("企业简介")
    private String enterpriseIntroduction;

    @ApiModelProperty("营业执照开始时间")
    private LocalDate businessLicenseStartDate;

    @ApiModelProperty("营业执照结束时间")
    private LocalDate businessLicenseEndDate;

    @ApiModelProperty("营业执照文件")
    private String businessLicenseFile;

    @ApiModelProperty("企业注册来源（0.系统注册，n.其他系统注册）")
    private Integer registerSource;

    @ApiModelProperty("企业注册来源名称")
    private String registerSourceName;

    @ApiModelProperty("企业信用分")
    private Integer integrityScore;

    @ApiModelProperty("综合评分")
    private BigDecimal totalScore;

    @ApiModelProperty("状态（0：禁用，1：启用）")
    private Boolean status;

    @ApiModelProperty("状态（0：禁用，1：启用）")
    private String statusName;
    @ApiModelProperty("创建人id")
    private Long createdBy;
    @ApiModelProperty("创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;
    @ApiModelProperty("更新人id")
    private Long updatedBy;
    @ApiModelProperty("更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;
    @ApiModelProperty("角色信息列表")
    private List<RoleInfo> roleInfoList;
    @ApiModelProperty("岗位信息")
    private List<StationInfo> stationList;

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return this.status ? "启用" : "禁用";
    }

}
