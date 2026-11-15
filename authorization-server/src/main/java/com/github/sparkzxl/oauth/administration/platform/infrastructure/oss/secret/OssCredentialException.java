package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import lombok.Getter;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;

/**
 * OSS凭据操作失败；仅携带固定错误码，不保留可能包含凭据的源异常。
 *
 * @author zhouxinlei
 * @see OssErrorCodeEnum
 * @since 2026-10-08
 */
@Getter
public final class OssCredentialException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * 获取结构化错误分类。
     */
    private final OssErrorCodeEnum errorCode;

    /**
     * 构建不包含材料、密文或底层异常正文的凭据异常。
     *
     * @param errorCode 固定凭据错误码
     */
    public OssCredentialException(OssErrorCodeEnum errorCode) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
    }

}
