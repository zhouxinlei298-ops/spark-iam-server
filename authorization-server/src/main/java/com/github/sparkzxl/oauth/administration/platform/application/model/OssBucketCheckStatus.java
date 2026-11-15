package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;

/**
 * 管理端可查看的检查状态；不公开凭据、位置描述或内部租约。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssBucketCheckStatus {

    String taskId;

    long configRevision;

    String operationType;

    String status;

    String capability;

    boolean currentRevision;

    OssBucketCheckResult result;
}
