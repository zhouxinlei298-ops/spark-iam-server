package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

/**
 * 从同一数据库事务中的权威配置重建完整运行快照。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public interface OssPublicationSnapshotBuilder {

    /**
     * 构造指定目标的新版本文档，拒绝部分或不一致的配置。
     *
     * @param target             可信发布目标
     * @param publicationVersion 已在目标行锁下分配的正版本号
     * @param previousDocument   上一已登记版本，保留历史授权读取目标；首次为null
     * @return 受控快照及其规范化摘要
     */
    OssPublicationDocument build(
            OssPublicationTargetDefinition target,
            long publicationVersion,
            String previousDocument);
}
