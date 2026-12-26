package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端密钥状态统计展示对象
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "ApplicationClientSecretStatusStatsVO", description = "客户端密钥状态统计展示对象")
public class ApplicationClientSecretStatusStatsVO implements Serializable {

    private static final long serialVersionUID = -4486902997776501253L;

    @ApiModelProperty(value = "生效中的密钥数量")
    private Long activeCount;

    @ApiModelProperty(value = "临近到期的密钥数量")
    private Long expiringCount;

    @ApiModelProperty(value = "已过期的密钥数量")
    private Long expiredCount;
}
