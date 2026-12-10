package com.github.sparkzxl.oauth.administration.platform.infrastructure.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * <p>
 * OSS 存储配置乐观锁抢占冲突：读取与更新之间配置版本已被并发变更。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@ResponseStatus(HttpStatus.CONFLICT)
public final class OssConcurrentModificationException extends RuntimeException {

    /**
     * 跨模块稳定错误码。
     */
    public static final String CODE = "OSS_CONFIGURATION_CONCURRENT_MODIFIED";

    /**
     * OssConcurrentModificationException构造器。
     */
    public OssConcurrentModificationException() {
        super("配置并发变更，请刷新后重试");
    }
}
