package com.github.sparkzxl.oauth.bootstrap.support.advice;

import com.github.sparkzxl.core.base.result.R;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.interfaces.OssPublicationTargetController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.OssPurposeBindingController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.OssStorageManagementController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * OSS 管理接口的权限边界响应。
 *
 * <p>通用登录过期、参数校验和未知异常由框架 {@code DefaultExceptionHandler} 或 Spring Boot
 * 错误兜底处理，本 advice 只负责 OSS 管理路由专属的权限拒绝语义。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Slf4j
@RestControllerAdvice(
        assignableTypes = {
                OssStorageManagementController.class,
                OssPurposeBindingController.class,
                OssPublicationTargetController.class
        })
public class OssStorageManagementExceptionAdvice {

    /**
     * 将管理权限不足映射为禁止访问。
     *
     * <p>权限拒绝是安全相关事件：必须保留告警与堆栈，否则越权尝试在日志中无迹可查。</p>
     *
     * @param error 需要映射为安全响应的异常
     * @return 403权限不足响应
     */
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<R<?>> denied(SecurityException error) {
        log.warn("OSS storage management access denied", error);
        return ResponseEntity.status(403).body(R.fail(403, "无权管理平台OSS配置"));
    }

}
