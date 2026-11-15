package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import lombok.Getter;

/**
 * <p>
 * Passkey RP 配置不可用或非法时抛出的管理面配置异常。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Getter
public class PasskeyConfigurationException extends RuntimeException {

    private final String userMessage;

    /**
     * PasskeyConfigurationException构造器。
     *
     * @param userMessage 用户消息参数
     */
    public PasskeyConfigurationException(String userMessage) {
        super(userMessage);
        this.userMessage = userMessage;
    }

    /**
     * PasskeyConfigurationException构造器。
     *
     * @param userMessage 用户消息参数
     * @param cause       cause参数
     */
    public PasskeyConfigurationException(String userMessage, Throwable cause) {
        super(userMessage, cause);
        this.userMessage = userMessage;
    }

}
