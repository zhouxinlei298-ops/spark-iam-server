package com.github.sparkzxl.oauth.protection.domain.model;

import lombok.Getter;

/**
 * 保护批量任务状态。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Getter
public enum ProtectionBulkTaskStatus {

    /**
     * 待执行。
     */
    PENDING("PENDING", "待执行"),
    /**
     * 执行中。
     */
    RUNNING("RUNNING", "执行中"),
    /**
     * 已暂停。
     */
    PAUSED("PAUSED", "已暂停"),
    /**
     * 校验中。
     */
    VERIFYING("VERIFYING", "校验中"),
    /**
     * 待切换。
     */
    READY_TO_SWITCH("READY_TO_SWITCH", "待切换"),
    /**
     * 切换中；只有已确认运行模式 CAS 的任务才能进入该状态。
     */
    SWITCHING("SWITCHING", "切换中"),
    /**
     * 已完成。
     */
    COMPLETED("COMPLETED", "已完成"),
    /**
     * 失败。
     */
    FAILED("FAILED", "失败"),
    /**
     * 已取消。
     */
    CANCELLED("CANCELLED", "已取消"),
    /**
     * 预检失败。
     */
    PRECHECK_FAILED("PRECHECK_FAILED", "预检失败"),
    /**
     * 需要回滚。
     */
    ROLLBACK_REQUIRED("ROLLBACK_REQUIRED", "需要回滚");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    ProtectionBulkTaskStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值与未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应状态
     */
    public static ProtectionBulkTaskStatus fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("保护批量任务状态编码不能为空");
        }
        for (ProtectionBulkTaskStatus value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的保护批量任务状态编码：" + code);
    }

    /**
     * 判断是否允许调度器认领。
     *
     * @return 可认领时返回 true
     */
    public boolean claimable() {
        return this == PENDING || this == PAUSED || this == RUNNING || this == VERIFYING;
    }

    /**
     * 判断是否终态。
     *
     * @return 终态返回 true
     */
    public boolean terminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED
                || this == PRECHECK_FAILED || this == ROLLBACK_REQUIRED;
    }
}
