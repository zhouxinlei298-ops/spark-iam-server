package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * 附加验证凭据展示响应。
 * </p>
 * <p>
 * 只暴露展示用字段：不含 secret、投递目标密文或任何可还原明文的材料。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "VerificationCredentialVO", description = "附加验证凭据展示响应")
public class VerificationCredentialVO {

    @ApiModelProperty("附加验证方法")
    private final String verificationMethod;
    @ApiModelProperty("实例标识")
    private final String instanceId;
    @ApiModelProperty("展示名称")
    private final String displayName;
    @ApiModelProperty("脱敏投递目标")
    private final String targetMasked;
    @ApiModelProperty("状态：ACTIVE/DISABLED/RETIRING")
    private final String status;
    @ApiModelProperty("验证时间")
    private final LocalDateTime verifiedAt;
    @ApiModelProperty("最近使用时间")
    private final LocalDateTime lastUsedAt;
    @ApiModelProperty("是否为待确认绑定")
    private final boolean pendingConfirmation;
}
