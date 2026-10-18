package org.apollo.oauth.administration.authentication.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 租户认证页受控资产VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TenantAuthPageAssetVO", description = "租户认证页受控资产VO对象")
public class TenantAuthPageAssetVO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "上传租户")
    private String tenantId;

    @ApiModelProperty(value = "LOGO/BACKGROUND")
    private String assetType;

    @ApiModelProperty(value = "仅 image/png,image/jpeg,image/webp")
    private String mimeType;

    @ApiModelProperty(value = "最大 2097152", example = "1")
    private Long contentLength;

    @ApiModelProperty(value = "内容 SHA-256")
    private String sha256;

    @ApiModelProperty(value = "认证页同源二进制内容")
    private byte[] content;

    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    private Long createdBy;


}
