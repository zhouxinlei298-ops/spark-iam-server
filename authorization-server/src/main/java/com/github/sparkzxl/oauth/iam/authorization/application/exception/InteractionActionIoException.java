package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import java.io.IOException;

/**
 * 作用域内 IO 失败的内部包装，保证 {@code OauthContextScope} 正常关闭后再原样重抛。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
public final class InteractionActionIoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient IOException ioException;

    /**
     * 创建 IO 异常包装。
     *
     * @param ioException 原始 IO 异常
     */
    public InteractionActionIoException(IOException ioException) {
        super(ioException);
        this.ioException = ioException;
    }

    /**
     * 获取原始 IO 异常。
     *
     * @return 原始 IO 异常
     */
    public IOException getIOException() {
        return ioException;
    }
}
