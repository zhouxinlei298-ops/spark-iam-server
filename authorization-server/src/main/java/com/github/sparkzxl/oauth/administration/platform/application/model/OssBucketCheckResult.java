package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;

/**
 * 固定配置版本下的脱敏桶检查结果，不携带供应商原始响应。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssBucketCheckResult {

    /**
     * SUCCEEDED、FAILED或UNSUPPORTED。
     */
    String status;

    /**
     * SUPPORTED、UNKNOWN或UNSUPPORTED。
     */
    String capability;

    /**
     * 存储桶是否已存在。
     */
    boolean bucketExists;

    /**
     * 无公开桶策略及ACL的检查结论；不代替账号最小权限验证。
     */
    boolean privateBucketVerified;

    /**
     * 是否由本次请求创建。
     */
    boolean bucketCreated;

    /**
     * 服务账号开通能力边界。
     */
    String serviceAccountCapability;

    /**
     * 脱敏原因码，不含原始异常。
     */
    String errorCode;
}
