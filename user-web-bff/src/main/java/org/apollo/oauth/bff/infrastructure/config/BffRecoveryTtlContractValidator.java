package org.apollo.oauth.bff.infrastructure.config;

import org.jspecify.annotations.NonNull;

import java.time.Duration;

/**
 * <p>
 * BFF 侧的恢复 TTL 启动校验。
 * </p>
 *
 * <p>框架只负责读取与执行恢复 TTL，不新增扩展点；「恢复记录 TTL ≤ 客户端 state 事务 TTL」的关系必须由
 * 同时持有两者的 BFF 在启动期校验：恢复记录比 state 活得久时会引导浏览器进入无法验证的回调，
 * 因此该关系不成立时直接阻断启动（fail-closed，ADR-0004 D5.1、能力清单 C5）。</p>
 *
 * <p>除上述关系外，还校验「交互 TTL + 恢复 TTL ≤ state TTL」：两条时钟起点不同——BFF 的 state 事务在
 * 发起授权时开始计时，交互在浏览器到达授权端点之后才创建——state TTL 不长于交互 TTL 时，state 必然先到期，
 * 用户走恢复时 BFF 校验自身 state 已失败，功能表现为"配了但没生效"。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
public final class BffRecoveryTtlContractValidator {

    /**
     * 框架恢复记录 TTL 配置键。
     */
    public static final String RECOVERY_TTL_PROPERTY = "spark-iam.authorization-server.web.interaction-recovery-ttl";

    /**
     * 框架交互 TTL 配置键。
     */
    public static final String INTERACTION_TTL_PROPERTY = "spark-iam.authorization-server.web.interaction-ttl";

    /**
     * 框架交互 TTL 的默认值（镜像 {@code AuthorizationServerConfigurationSettings.Web#interactionTtl}）。
     *
     * <p>属性未声明时框架按该默认值创建交互；校验必须按同一口径推算，否则会把"未声明"误判成 0 而放行。
     * 框架默认值变更时需同步此处。</p>
     */
    public static final Duration DEFAULT_INTERACTION_TTL = Duration.ofMinutes(5);

    /**
     * 创建并校验恢复 TTL 契约。
     *
     * @param stateTtl       客户端（BFF 登录事务）state TTL
     * @param recoveryTtl    框架恢复记录 TTL；{@code null} 表示未启用恢复能力
     * @param interactionTtl 框架交互 TTL；{@code null} 表示按框架默认值
     * @throws IllegalStateException 恢复 TTL 大于 state TTL，或交互 TTL + 恢复 TTL 超出 state TTL 时抛出
     */
    public BffRecoveryTtlContractValidator(Duration stateTtl, Duration recoveryTtl, Duration interactionTtl) {
        if (recoveryTtl == null || stateTtl == null) {
            // 未启用恢复能力（或未配置 state TTL）：行为与今天完全一致，无契约可校验。
            return;
        }
        if (recoveryTtl.compareTo(stateTtl) > 0) {
            throw new IllegalStateException("interaction recovery TTL must not exceed the BFF state TTL: "
                    + RECOVERY_TTL_PROPERTY + "=" + recoveryTtl + " > spark-iam.bff.state-ttl=" + stateTtl
                    + ". Recovery records must expire no later than the client state transaction, otherwise the "
                    + "browser would be sent to a callback that can no longer be validated.");
        }
        Duration effectiveInteractionTtl = getEffectiveInteractionTtl(stateTtl, interactionTtl);
        if (effectiveInteractionTtl.plus(recoveryTtl).compareTo(stateTtl) > 0) {
            throw new IllegalStateException("BFF state TTL must cover the interaction TTL plus the recovery TTL: "
                    + INTERACTION_TTL_PROPERTY + "=" + effectiveInteractionTtl + " + " + RECOVERY_TTL_PROPERTY + "="
                    + recoveryTtl + " > spark-iam.bff.state-ttl=" + stateTtl
                    + ". Set e.g. interaction-ttl=2m, interaction-recovery-ttl=3m, bff.state-ttl=10m, or disable "
                    + "recovery by removing " + RECOVERY_TTL_PROPERTY + ".");
        }
    }

    private @NonNull Duration getEffectiveInteractionTtl(Duration stateTtl, Duration interactionTtl) {
        Duration effectiveInteractionTtl = interactionTtl == null ? DEFAULT_INTERACTION_TTL : interactionTtl;
        if (stateTtl.compareTo(effectiveInteractionTtl) <= 0) {
            throw new IllegalStateException("BFF state TTL must exceed the interaction TTL: spark-iam.bff.state-ttl="
                    + stateTtl + " <= " + INTERACTION_TTL_PROPERTY + "=" + effectiveInteractionTtl
                    + ". The state transaction is created when the BFF starts the authorization, while the interaction "
                    + "is created after the browser reaches the authorization endpoint; with equal TTLs the state "
                    + "expires first and automatic recovery can never pass the callback state check.");
        }
        return effectiveInteractionTtl;
    }
}
