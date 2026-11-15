package com.github.sparkzxl.oauth.administration.authentication.application.model;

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
 * 租户SSO策略更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TenantSsoPolicyUpdateDTO", description = "租户SSO策略更新对象")
public class TenantSsoPolicyUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1205664430513642412L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "空闲超时秒数", example = "1")
    private Integer idleTimeoutSeconds;

    @ApiModelProperty(value = "最大生命周期秒数", example = "1")
    private Integer maxLifetimeSeconds;

    @ApiModelProperty(value = "是否启用SSO 0否/1是", example = "1")
    private Boolean enabled;

}
