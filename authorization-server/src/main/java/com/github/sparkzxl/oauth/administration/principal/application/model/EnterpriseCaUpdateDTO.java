package com.github.sparkzxl.oauth.administration.principal.application.model;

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
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 企业CA信息表更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseCaUpdateDTO", description = "企业CA信息表更新对象")
public class EnterpriseCaUpdateDTO implements Serializable {

    private static final long serialVersionUID = 5653274992998971877L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;

    @ApiModelProperty(value = "CA供应商")
    private String caSupplier;

    @ApiModelProperty(value = "CA供应商名称")
    private String caSupplierName;

    @ApiModelProperty("UKey序列号")
    private String caUkeySn;

    @ApiModelProperty(value = "绑定时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime bindTime;

    @ApiModelProperty(value = "绑定用户ID", example = "1")
    private Long bindUserId;

    @ApiModelProperty("绑定用户账号")
    private String bindUserAccount;

    @ApiModelProperty(value = "绑定用户姓名")
    private String bindUserName;

    @ApiModelProperty("渠道id")
    private String channelId;

    @ApiModelProperty("CA颁发者")
    private String caIssuer;

    @ApiModelProperty("生效时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime effectiveTime;

    @ApiModelProperty(value = "到期时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime expirationTime;

    @ApiModelProperty(value = "CA原始数据")
    private String caOriginalData;

    @ApiModelProperty(value = "状态（0：禁用，1：启用）")
    private Boolean status;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

}
