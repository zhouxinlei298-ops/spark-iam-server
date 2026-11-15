package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import java.util.List;

/**
 * 应用 MFA 策略三维模型快照。
 *
 * <p>表达 (触发条件 + 通道优先级 + 目标 ACR + 记住设备)，由保障策略求值器消费。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class ApplicationMfaPolicySnapshot implements Serializable {

    private static final long serialVersionUID = 2L;

    private final String triggerMode;
    private final List<String> triggerScopes;
    private final List<String> channelPriority;
    private final String targetAcr;
    private final boolean rememberDevice;
    private final Integer rememberTtl;
    private final boolean enabled;

    /**
     * ApplicationMfaPolicySnapshot构造器。
     *
     * @param triggerMode     triggerMode参数
     * @param triggerScopes   trigger作用域参数
     * @param channelPriority channelPriority参数
     * @param targetAcr       目标ACR参数
     * @param rememberDevice  remember设备参数
     * @param rememberTtl     rememberTTL参数
     * @param enabled         启用标记
     */
    public ApplicationMfaPolicySnapshot(String triggerMode, List<String> triggerScopes,
                                        List<String> channelPriority, String targetAcr,
                                        boolean rememberDevice, Integer rememberTtl, boolean enabled) {
        this.triggerMode = triggerMode;
        this.triggerScopes = triggerScopes;
        this.channelPriority = channelPriority;
        this.targetAcr = targetAcr;
        this.rememberDevice = rememberDevice;
        this.rememberTtl = rememberTtl;
        this.enabled = enabled;
    }

    /**
     * 获取TriggerMode。
     *
     * @return 字符串结果
     */
    public String getTriggerMode() {
        return triggerMode;
    }

    /**
     * 获取Trigger作用域。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<String> getTriggerScopes() {
        return triggerScopes;
    }

    /**
     * 获取ChannelPriority。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<String> getChannelPriority() {
        return channelPriority;
    }

    /**
     * 获取目标ACR。
     *
     * @return 字符串结果
     */
    public String getTargetAcr() {
        return targetAcr;
    }

    /**
     * 判断Remember设备。
     *
     * @return 是否成功
     */
    public boolean isRememberDevice() {
        return rememberDevice;
    }

    /**
     * 获取RememberTTL。
     *
     * @return 受影响行数
     */
    public Integer getRememberTtl() {
        return rememberTtl;
    }

    /**
     * 判断启用。
     *
     * @return 是否成功
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 规则是否处于激活状态（启用且配置了触发模式与通道）。
     *
     * @return 是否激活
     */
    public boolean isActive() {
        return enabled && triggerMode != null && channelPriority != null && !channelPriority.isEmpty();
    }
}
