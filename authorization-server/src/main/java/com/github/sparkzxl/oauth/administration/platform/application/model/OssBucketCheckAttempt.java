package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;

/**
 * 带租约防护令牌的不可变执行快照；只在内存中使用。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssBucketCheckAttempt {

    long taskId;

    long fencingToken;

    String owner;

    String operationType;

    OssStorageDefinition configuration;
}
