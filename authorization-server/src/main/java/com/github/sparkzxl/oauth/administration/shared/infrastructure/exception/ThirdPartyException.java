package com.github.sparkzxl.oauth.administration.shared.infrastructure.exception;

import com.github.sparkzxl.core.support.BaseException;
import com.github.sparkzxl.core.support.code.IErrorCode;
import lombok.Getter;

/**
 * @author leo
 * @version v1.0.0
 * @Description : 三方异常
 * @Create on : 2024/7/26 14:41
 * @since 2026-10-08
 **/
@Getter
public class ThirdPartyException extends RuntimeException implements BaseException {

    private static final long serialVersionUID = 1524707078352714402L;
    /**
     * 具体异常码
     */
    private final String errorCode;

    /**
     * 异常信息
     */
    private final String errorMsg;

    /**
     * ThirdPartyException构造器。
     *
     * @param errorCode 错误编码参数
     */
    public ThirdPartyException(IErrorCode errorCode) {
        super(errorCode.getErrorMsg());
        this.errorCode = errorCode.getErrorCode();
        this.errorMsg = errorCode.getErrorMsg();
    }

    /**
     * ThirdPartyException构造器。
     *
     * @param errorCode    错误编码参数
     * @param errorMessage 错误消息参数
     */
    public ThirdPartyException(final String errorCode, final String errorMessage) {
        super(errorMessage);
        this.errorCode = errorCode;
        this.errorMsg = errorMessage;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getErrorCode() {
        return this.errorCode;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getErrorMsg() {
        return this.errorMsg;
    }
}
