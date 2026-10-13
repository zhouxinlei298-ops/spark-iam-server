package org.apollo.oauth.administration.platform.application.service.sms;

import org.apollo.oauth.sharedkernel.messaging.SmsPlatformEnum;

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
