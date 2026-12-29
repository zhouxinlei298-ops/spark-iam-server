package com.github.sparkzxl.oauth.administration.platform.infrastructure.exception;

import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import lombok.Getter;

/**
 * OSS 发布快照与权威配置不一致；携带受控错误码，供全局处理器转译为稳定契约响应。
 *
 * <p>继承 {@link IllegalStateException} 保持既有事务回滚与 provision 链路的异常语义：
 * 视为发布前置校验失败，fail-closed，不静默降级。</p>
 *
 * @author zhouxinlei
 * @see OssErrorCodeEnum
 * @since 2026-12-29
 */
@Getter
public class OssPublicationSnapshotMismatchException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * 获取结构化错误分类。
     */
    private final OssErrorCodeEnum errorCode;

    /**
     * 以受控错误码与原始诊断文案构建快照不一致异常。
     *
     * @param errorCode 受控错误码
     * @param message   与权威配置差异相关的诊断文案
     */
    public OssPublicationSnapshotMismatchException(OssErrorCodeEnum errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
