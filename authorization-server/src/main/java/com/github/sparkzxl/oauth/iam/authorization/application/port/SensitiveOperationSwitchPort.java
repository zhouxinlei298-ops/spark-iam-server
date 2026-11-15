package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * 敏感操作总开关端口（0013 方案 §4）。
 *
 * <p>调用期读取（非构造期快照）：配置层经 Nacos 热重绑 {@code SensitiveOperationProperties}
 * 后，本端口实现方返回新值，引用方无需重启。application 层不直接依赖 infrastructure
 * 配置类，由 infrastructure 装配适配器桥接。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
public interface SensitiveOperationSwitchPort {

    /**
     * 读取总开关当前值。
     *
     * @return false = 挑战链与执行端全链路豁免（显式运维豁免）；默认 true（fail-closed）
     */
    boolean enabled();
}
