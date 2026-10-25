package org.apollo.oauth.administration.principal.application.model;

import com.github.sparkzxl.oss.attachment.RefreshAttachmentUrls;
import com.github.sparkzxl.oss.attachment.UploadFileModel;
import java.util.List;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 企业认证信息VO对象
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseAuthVO", description = "企业认证信息VO对象")
@RefreshAttachmentUrls
public class EnterpriseAuthVO implements Serializable {

    private static final long serialVersionUID = -6850504859263456738L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "企业类型")
    private String enterpriseType;

    @ApiModelProperty("企业类型名称")
    private String enterpriseTypeName;

    @ApiModelProperty("认证方式：0-人工认证，1-CA认证")
    private Integer authType;

    @ApiModelProperty("认证方式名称")
    private String authTypeName;

    @ApiModelProperty(value = "省行政区域码")
    private String provinceCode;

    @ApiModelProperty(value = "省行政区域码名称")
    private String provinceCodeName;

    @ApiModelProperty(value = "市行政区域码")
    private String cityCode;

    @ApiModelProperty(value = "市行政区域码名称")
    private String cityCodeName;

    @ApiModelProperty(value = "区行政区域码")
    private String areaCode;

    @ApiModelProperty(value = "区行政区域码名称")
    private String areaCodeName;

    @ApiModelProperty("注册地址")
    private String registerAddress;

    @ApiModelProperty(value = "法定代表人")
    private String legalPersonName;

    @ApiModelProperty(value = "成立日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    private LocalDate establishDate;

    @ApiModelProperty(value = "营业执照文件")
    private List<UploadFileModel> businessLicenseFile;

    @ApiModelProperty("经办人授权书")
    private List<UploadFileModel> agentAuthorizationFile;

    @ApiModelProperty(value = "申请人名称")
    private String applyUserName;

    @ApiModelProperty(value = "申请人手机号")
    @ToString.Exclude
    private String applyUserPhone;

    @ApiModelProperty(value = "账号ID", example = "1")
    private Long userId;

    @ApiModelProperty(value = "账号")
    private String username;

    @ApiModelProperty(value = "账号名称")
    private String name;

    @ApiModelProperty("认证通过状态（0：未通过，1：通过）")
    private Boolean applyPass;

    @ApiModelProperty(value = "认证结果")
    private Integer applyResult;

    @ApiModelProperty(value = "认证结果名称")
    private String applyResultName;

    @ApiModelProperty(value = "认证失败原因")
    private String applyFailReason;

    @ApiModelProperty("认证通过时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime passTime;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;
}
