package com.github.sparkzxl.oauth.administration.platform.application.exception;

import com.github.sparkzxl.core.support.code.IErrorCode;

/**
 * 短信异常
 *
 * @author zhouxinlei
 * @since 2023-06-06 16:31:02
 */
public enum SmsErrorCode implements IErrorCode {
    SMS_CODE_ERROR("A0240", "用户验证码错误"),
    SMS_CODE_TIMEOUT_ERROR("A0241", "用户验证码已过期"),
    SMS_CODE_MATCH_ERROR("A0241", "用户验证码输入错误"),
    ;

    final String errorCode;

    final String errorMsg;

    SmsErrorCode(String errorCode, String errorMsg) {
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
    }

    @Override
    public String getErrorCode() {
        return this.errorCode;
    }

    @Override
    public String getErrorMsg() {
        return this.errorMsg;
    }
}
