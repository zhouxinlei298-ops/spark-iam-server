package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import lombok.Value;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCapabilityEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckStatusEnum;

/**
 * 检查任务语句契约值；XML不得通过OGNL自行解析枚举。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Value
public class OssStorageCheckStatementState {

    /**
     * 待执行状态。
     */
    String checkStatusPending;

    /**
     * 执行中状态。
     */
    String checkStatusRunning;

    /**
     * 失败状态。
     */
    String checkStatusFailed;

    /**
     * 未确认能力。
     */
    String capabilityUnknown;

    /**
     * 配置已变化错误码。
     */
    String errorCodeConfigurationChanged;

    /**
     * 构建受控契约值。
     *
     * @return 默认契约值
     */
    public static OssStorageCheckStatementState defaults() {
        return new OssStorageCheckStatementState(
                OssStorageCheckStatusEnum.PENDING.getCode(),
                OssStorageCheckStatusEnum.RUNNING.getCode(),
                OssStorageCheckStatusEnum.FAILED.getCode(),
                OssStorageCapabilityEnum.UNKNOWN.getCode(),
                OssErrorCodeEnum.CONFIGURATION_CHANGED.getCode());
    }
}
