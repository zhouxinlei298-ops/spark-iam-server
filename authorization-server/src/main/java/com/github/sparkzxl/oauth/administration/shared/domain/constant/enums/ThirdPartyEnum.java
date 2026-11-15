package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import com.github.sparkzxl.core.support.code.IErrorCode;
import lombok.Getter;

/**
 * <p>
 * 三方异常枚举类
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-09 15:09:06
 */
@Getter
public enum ThirdPartyEnum implements IErrorCode {

    DATA_GATEWAY_ERROR("D0003", "对接平台接口异常:{}"),
    ;

    final String errorCode;

    final String errorMsg;

    ThirdPartyEnum(String errorCode, String errorMsg) {
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
    }
}
