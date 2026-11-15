package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 单次持久化发布租约，携带防护令牌和不可变文档，不包含客户端或密钥。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
@Getter
@RequiredArgsConstructor
public final class OssPublicationAttempt {

    private final long taskId;

    private final long targetId;

    private final long publicationVersion;

    private final long fencingToken;

    private final String owner;

    private final String payload;

    private final String sha256;

    private final OssPublicationTargetDefinition target;
}
