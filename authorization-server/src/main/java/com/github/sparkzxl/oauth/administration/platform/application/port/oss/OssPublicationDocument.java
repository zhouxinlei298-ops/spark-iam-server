package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import lombok.Getter;

/**
 * 不包含明文凭据的完整发布文档与规范化摘要。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
@Getter
public final class OssPublicationDocument {

    private final String payload;

    private final String sha256;

    /**
     * 固定可回读校验的文档和摘要。
     *
     * @param payload 已校验的版本快照文档
     * @param sha256  规范化内容的SHA-256摘要
     */
    public OssPublicationDocument(String payload, String sha256) {
        if (payload == null
                || payload.isEmpty()
                || sha256 == null
                || !sha256.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("发布文档或摘要无效");
        }
        this.payload = payload;
        this.sha256 = sha256;
    }
}
