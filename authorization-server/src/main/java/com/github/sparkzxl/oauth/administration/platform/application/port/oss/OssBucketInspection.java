package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckResult;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;

/**
 * 固定配置下的供应商桶管理端口；不接受浏览器任意桶或管理账号。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public interface OssBucketInspection {

    /**
     * 执行受控操作并返回脱敏结果，供应商异常不得穿透响应。
     *
     * @param configuration 已经校验并固定版本的存储配置
     * @param operationType CONNECT、VERIFY_BUCKET或CREATE_BUCKET操作编码
     * @return 不包含凭据或供应商原始异常的检查结果
     */
    OssBucketCheckResult inspect(OssStorageDefinition configuration, String operationType);
}
