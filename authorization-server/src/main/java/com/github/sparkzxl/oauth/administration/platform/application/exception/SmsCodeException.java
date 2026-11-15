package com.github.sparkzxl.oauth.administration.platform.application.exception;

import com.github.sparkzxl.core.support.BaseUncheckedException;
import com.github.sparkzxl.core.support.code.IErrorCode;
import lombok.Getter;

/**
 * 短信验证码异常
 *
 * @author zhouxinlei
 * @since 2024-10-09 15:03:20
 */
@Getter
public class SmsCodeException extends BaseUncheckedException {

    /**
     * SmsCodeException构造器。
     *
     * @param errorCode 错误编码参数
     */
    public SmsCodeException(IErrorCode errorCode) {
        super(errorCode);
    }

    /**
     * SmsCodeException构造器。
     *
     * @param message 消息参数
     */
    public SmsCodeException(String message) {
        super(SmsErrorCode.SMS_CODE_ERROR.getErrorCode(), message);
    }
}
