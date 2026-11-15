package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.infrastructure.exception.FlowGraphContractUpgradeRequiredException;

/**
 * <p>
 * 统一校验只读图接口的版本参数，拒绝缺失、非数字及未知版本。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-08 14:04:12
 */
public final class FlowGraphContractGuard {
    private FlowGraphContractGuard() {
    }

    public static void requireV2(String value) {
        if (!"2".equals(value)) {
            throw new FlowGraphContractUpgradeRequiredException();
        }
    }
}
