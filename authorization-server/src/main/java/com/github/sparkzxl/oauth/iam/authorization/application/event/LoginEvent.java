package com.github.sparkzxl.oauth.iam.authorization.application.event;

import org.springframework.context.ApplicationEvent;

/**
 * 登录事件
 *
 * @author zhouxinlei
 * @since 2024-03-27 09:34:46
 */
public class LoginEvent extends ApplicationEvent {

    /**
     * LoginEvent构造器。
     *
     * @param source 来源参数
     */
    public LoginEvent(Object source) {
        super(source);
    }
}
