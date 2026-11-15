package com.github.sparkzxl.oauth.bff.infrastructure.config;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebContracts;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * BFF 侧恢复 TTL 启动校验测试（ADR-0004 D5.1）。
 */
class BffRecoveryTtlContractValidatorTest {

    @Test
    void recoveryTtlNotGreaterThanStateTtlIsAccepted() {
        // 采纳取值：交互 2m + 恢复 3m ≤ state 10m。
        new BffRecoveryTtlContractValidator(Duration.ofMinutes(10), Duration.ofMinutes(3), Duration.ofMinutes(2));
    }

    @Test
    void recoveryTtlGreaterThanStateTtlBlocksStartup() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new BffRecoveryTtlContractValidator(Duration.ofMinutes(2), Duration.ofMinutes(3),
                        Duration.ofMinutes(1)));

        assertEquals(true, failure.getMessage().contains(
                AuthorizationServerWebContracts.INTERACTION_RECOVERY_TTL_PROPERTY));
    }

    @Test
    void missingRecoveryTtlKeepsBehaviourUnchanged() {
        // 未配置恢复 TTL：不启用恢复能力，无契约可校验。
        new BffRecoveryTtlContractValidator(Duration.ofMinutes(5), null, null);
        new BffRecoveryTtlContractValidator(Duration.ofSeconds(1), null, Duration.ofMinutes(30));
    }

    @Test
    void stateTtlMustExceedInteractionTtl() {
        // state 与交互等长：state 的时钟先起步，必然先到期 → 自动恢复永远过不了回调校验。
        IllegalStateException equal = assertThrows(IllegalStateException.class,
                () -> new BffRecoveryTtlContractValidator(Duration.ofMinutes(5), Duration.ofMinutes(3),
                        Duration.ofMinutes(5)));
        assertEquals(true, equal.getMessage().contains("must exceed the interaction TTL"));

        // 未声明交互 TTL 时按框架默认 5m 推算，不能当成 0 放行。
        assertThrows(IllegalStateException.class,
                () -> new BffRecoveryTtlContractValidator(Duration.ofMinutes(5), Duration.ofMinutes(3), null));
        new BffRecoveryTtlContractValidator(Duration.ofMinutes(10), Duration.ofMinutes(3), null);
    }

    @Test
    void stateTtlMustCoverInteractionPlusRecovery() {
        // 4m 容不下 2m 交互 + 3m 恢复窗口：恢复记录有效期内 state 已无法校验。
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new BffRecoveryTtlContractValidator(Duration.ofMinutes(4), Duration.ofMinutes(3),
                        Duration.ofMinutes(2)));

        assertEquals(true, failure.getMessage().contains("must cover the interaction TTL plus the recovery TTL"));
        // 边界：交互 + 恢复恰好等于 state 时放行（采纳取值 2m + 3m ≤ 10m 也有充足余量）。
        new BffRecoveryTtlContractValidator(Duration.ofMinutes(5), Duration.ofMinutes(3), Duration.ofMinutes(2)
                .minusSeconds(1));
        new BffRecoveryTtlContractValidator(Duration.ofMinutes(5), Duration.ofMinutes(3), Duration.ofMinutes(2));
    }
}
