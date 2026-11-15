package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;

/**
 * 数据库分配版本及Nacos回读确认状态；不代表消费端已经生效。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssPublicationStatus {

    /**
     * 数据库事务已经提交的最大发布版本，0表示尚无任务。
     */
    long databaseVersion;

    /**
     * 已经完成Nacos摘要与版本回读校验的版本，0表示未确认。
     */
    long publishedVersion;

    /**
     * 最新发布任务状态。
     */
    String status;

    /**
     * 已确认快照的SHA-256摘要，不含凭据。
     */
    String publishedDigest;
}
