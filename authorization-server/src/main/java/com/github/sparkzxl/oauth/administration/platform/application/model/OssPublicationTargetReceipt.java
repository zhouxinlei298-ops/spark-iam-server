package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 单个OSS分发目标的发布回执。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
@RequiredArgsConstructor
public class OssPublicationTargetReceipt {

    /**
     * 发布目标ID。
     */
    private final long targetId;

    /**
     * Nacos 配置 DataId。
     */
    private final String dataId;

    /**
     * Nacos分组。
     */
    private final String groupName;

    /**
     * 发布任务ID。
     */
    private final long taskId;

    /**
     * 目标内单调发布版本。
     */
    private final long publicationVersion;

    /**
     * 发布任务状态。
     */
    private final String publicationStatus;
}
