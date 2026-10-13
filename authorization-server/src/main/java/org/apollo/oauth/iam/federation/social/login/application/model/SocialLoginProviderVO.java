package org.apollo.oauth.iam.federation.social.login.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 社交登录提供方展示对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "SocialLoginProviderVO", description = "统一登录社交登录源")
public class SocialLoginProviderVO implements Serializable {

    private static final long serialVersionUID = 632777161186828708L;

    @ApiModelProperty("社交登录源 ID")
    private String providerId;

    @ApiModelProperty("社交登录源名称")
    private String displayName;
}
