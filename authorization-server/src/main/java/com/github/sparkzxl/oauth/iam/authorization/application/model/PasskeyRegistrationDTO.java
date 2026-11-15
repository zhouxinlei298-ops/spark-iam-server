package com.github.sparkzxl.oauth.iam.authorization.application.model;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyRegistrationCommand;

/**
 * Passkey注册请求参数。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 09:57
 */
@Getter
@Setter
public class PasskeyRegistrationDTO {
    private String deviceName;
    private String challengeId;
    private String id;
    private String rawId;
    private String type;
    private String clientDataJson;
    private String attestationObject;
    private String transports;

    /**
     * 命令。
     *
     * @return 处理结果
     */
    public PasskeyRegistrationCommand command() {
        require(deviceName, "deviceName");
        require(challengeId, "challengeId");
        require(id, "id");
        require(rawId, "rawId");
        require(type, "type");
        require(clientDataJson, "clientDataJson");
        require(attestationObject, "attestationObject");
        return new PasskeyRegistrationCommand(deviceName,
                new com.github.sparkzxl.iam.webauthn.WebAuthnRegistrationProof(challengeId, id, rawId, type,
                        clientDataJson, attestationObject, transports));
    }

    private static void require(String value, String field) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
