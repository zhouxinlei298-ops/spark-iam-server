package com.github.sparkzxl.oauth.administration.platform.application.port;

import com.github.sparkzxl.oauth.administration.platform.application.model.SmsSendContext;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsPlatformEnum;

/**
 * 短信发送策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface SmsSendStrategy {

    /**
     * 支持的短信平台
     *
     * @return 短信平台
     */
    SmsPlatformEnum supportPlatform();

    /**
     * 发送短信
     *
     * @param context 短信发送上下文
     */
    void send(SmsSendContext context);
}
