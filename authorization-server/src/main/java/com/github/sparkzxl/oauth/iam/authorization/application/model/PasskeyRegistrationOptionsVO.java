package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;

/**
 * <p>
 * Passkey 注册 options 响应。
 * </p>
 * <p>
 * 只包含一次性 challenge 引用与浏览器 WebAuthn API 所需的 publicKey 结构；不含任何服务端校验结论。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@ApiModel(value = "PasskeyRegistrationOptionsVO", description = "Passkey 注册 options 响应")
public class PasskeyRegistrationOptionsVO {

    @ApiModelProperty("服务端 challenge 引用")
    private final String challengeId;

    @ApiModelProperty("浏览器 PublicKeyCredentialCreationOptions")
    private final Map<String, Object> publicKey;

    @ApiModelProperty("challenge 过期时间（epoch 毫秒）")
    private final long expiresAt;

    /**
     * 创建不可变 publicKey 副本。
     *
     * @param challengeId challenge 引用
     * @param publicKey   浏览器 options
     * @param expiresAt   过期时间
     */
    public PasskeyRegistrationOptionsVO(String challengeId, Map<String, Object> publicKey, long expiresAt) {
        this.challengeId = challengeId;
        this.publicKey = publicKey == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(publicKey));
        this.expiresAt = expiresAt;
    }
}
