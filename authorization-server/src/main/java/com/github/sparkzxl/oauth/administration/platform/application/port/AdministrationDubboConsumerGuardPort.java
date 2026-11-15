package com.github.sparkzxl.oauth.administration.platform.application.port;

/**
 * Administration Dubbo 消费方准入端口（A-12，2026-11-05）。
 *
 * <p>DubboImpl（interfaces 层）依赖本端口而非 infrastructure 实现——未登记消费方
 * fail-closed 拒绝；实现按消费方声明应用名对照 allowlist（声明值不构成可信身份，
 * 跨租户一致性由消费方入口闸门负责）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public interface AdministrationDubboConsumerGuardPort {

    /**
     * 校验当前调用方已登记；未登记抛运行时异常拒绝。
     */
    void assertAllowed();
}
