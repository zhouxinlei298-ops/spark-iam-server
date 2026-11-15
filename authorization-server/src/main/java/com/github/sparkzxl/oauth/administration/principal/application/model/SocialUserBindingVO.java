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
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 社交用户绑定展示对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "SocialUserBindingVO", description = "标准社交绑定（脱敏）")
public class SocialUserBindingVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("绑定 ID")
    private Long id;

    @ApiModelProperty("租户 ID")
    private String tenantId;

    @ApiModelProperty("供应商目录编码")
    private String providerCode;

    @ApiModelProperty("供应商配置 publicId")
    private String providerConfigPublicId;

    @ApiModelProperty("绑定的本地用户 ID")
    private Long boundUserId;

    @ApiModelProperty("上游展示昵称")
    private String displayName;

    @ApiModelProperty("上游头像")
    private String avatar;

    @ApiModelProperty("脱敏后的外部 subject")
    private String providerSubjectMasked;

    @ApiModelProperty("状态：0-解绑或禁用，1-有效")
    private Boolean status;

    @ApiModelProperty("绑定时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime boundAt;

    @ApiModelProperty("资料最后一次成功刷新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime profileUpdatedAt;
}
