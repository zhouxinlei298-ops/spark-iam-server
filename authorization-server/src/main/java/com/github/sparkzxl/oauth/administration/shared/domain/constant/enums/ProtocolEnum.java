package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import lombok.Getter;

/**
 * 协议类型
 *
 * @author zhouxinlei
 * @since 2024-05-10 11:33:29
 */
@Getter
public enum ProtocolEnum {

    OIDC("oidc"),
    OAUTH("oauth"),
    CAS("cas"),
    SAML("saml");

    private final String value;

    ProtocolEnum(String value) {
        this.value = value;
    }

}
