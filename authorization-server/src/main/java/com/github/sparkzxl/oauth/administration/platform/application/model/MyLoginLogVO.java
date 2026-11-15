package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 当前用户登录记录视图。
 *
 * <p>自服务展示只保留登录行为和客户端摘要，不下发用户主键、账号、完整 UA、
 * 租户和审计字段。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "MyLoginLogVO", description = "当前用户登录记录视图对象")
public class MyLoginLogVO implements Serializable {

    private static final long serialVersionUID = 3983155688094565744L;

    @ApiModelProperty("登录时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime loginDate;

    @ApiModelProperty("登录是否成功")
    private Boolean success;

    @ApiModelProperty("脱敏登录IP")
    private String requestIp;

    @ApiModelProperty("浏览器")
    private String browser;

    @ApiModelProperty("浏览器版本")
    private String browserVersion;

    @ApiModelProperty("操作系统")
    private String operatingSystem;

    @ApiModelProperty("登录地点")
    private String location;

    @ApiModelProperty("登录描述")
    private String description;
}
