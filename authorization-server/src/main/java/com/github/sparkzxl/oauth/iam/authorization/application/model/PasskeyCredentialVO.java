package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * Passkey 凭据展示响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "PasskeyCredentialVO", description = "Passkey 凭据展示响应")
public class PasskeyCredentialVO {

    @ApiModelProperty("凭据主键")
    private final Long id;
    @ApiModelProperty("设备名称")
    private final String deviceName;
    @ApiModelProperty("RP ID")
    private final String rpId;
    @ApiModelProperty("状态：ACTIVE/DISABLED/REVOKED")
    private final String status;
    @ApiModelProperty("最近使用时间")
    private final LocalDateTime lastUsedAt;
    @ApiModelProperty("创建时间")
    private final LocalDateTime createdAt;
    @ApiModelProperty("是否允许云备份")
    private final boolean backupEligible;
    @ApiModelProperty("当前是否处于云备份状态")
    private final boolean backupState;
    @ApiModelProperty("是否存在克隆风险标记")
    private final boolean cloneWarning;
    @ApiModelProperty("认证器AAGUID；历史凭据可能为空")
    private final String aaguid;
    @ApiModelProperty("Yubico attestation类型；历史凭据可能为空")
    private final String attestationType;
    @ApiModelProperty("attestation statement fmt；历史凭据可能为空")
    private final String attestationFormat;
    @ApiModelProperty("注册时上报的transport")
    private final String transports;
    @ApiModelProperty("首次克隆风险时间")
    private final LocalDateTime cloneWarningAt;
}
