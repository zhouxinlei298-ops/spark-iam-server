package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationAttemptAuditPort;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 守卫：一次客户端认证尝试只允许解析一次策略行。
 *
 * <p>修复前 {@code allows()} 与 {@code recordFailure()/reset()} 各自加载策略，同一请求内同一行被读两次
 * （2026-09-21 端点统计：<code>/oauth/token</code>、<code>/oauth/introspect</code> 上
 * <code>sys_application_security_policy×2</code>）。本测试把"每次尝试仓储只被调用一次"固化为断言。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class ClientAuthenticationSecurityGuardTest {

    private static final String TENANT = "tenant-a";
    private static final String APP = "client-a";

    @Mock
    private ApplicationSecurityPolicyRepository policyRepository;
    @Mock
    private RedisOps redisOps;
    @Mock
    private AuthenticationAttemptAuditPort attemptRepository;
    @Mock
    private StringRedisTemplate stringRedisTemplate;

    private ClientAuthenticationSecurityGuard guard;

    @BeforeEach
    void setUp() {
        guard = new ClientAuthenticationSecurityGuard(policyRepository, redisOps, attemptRepository,
                new ObjectMapper());
    }

    @Test
    void failurePathLoadsPolicyOncePerAttempt() {
        policyConfigured();
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);
        when(stringRedisTemplate.execute(any(), anyList(), any(), any(), any(), any(), any())).thenReturn(1L);

        ClientAuthenticationSecurityGuard.ClientAuthDecision decision = guard.allows(TENANT, APP, "10.0.0.1");
        assertTrue(decision.allowed());
        guard.recordFailure(decision);

        verify(policyRepository, times(1)).findByTenantIdAndAppId(TENANT, APP);
    }

    @Test
    void successPathLoadsPolicyOncePerAttempt() {
        policyConfigured();
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);

        ClientAuthenticationSecurityGuard.ClientAuthDecision decision = guard.allows(TENANT, APP, "10.0.0.1");
        guard.reset(decision);

        verify(policyRepository, times(1)).findByTenantIdAndAppId(TENANT, APP);
        verify(redisOps).del(anyString());
    }

    @Test
    void everyAttemptLoadsPolicyOnce() {
        policyConfigured();
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);
        when(stringRedisTemplate.execute(any(), anyList(), any(), any(), any(), any(), any())).thenReturn(1L);

        guard.recordFailure(guard.allows(TENANT, APP, "10.0.0.1"));
        guard.recordFailure(guard.allows(TENANT, APP, "10.0.0.1"));

        verify(policyRepository, times(2)).findByTenantIdAndAppId(TENANT, APP);
    }

    @Test
    void lockedClientIsDeniedWithoutRecordingAnotherFailure() {
        policyConfigured();
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(true);

        ClientAuthenticationSecurityGuard.ClientAuthDecision decision = guard.allows(TENANT, APP, "10.0.0.1");

        assertFalse(decision.allowed());
        verify(policyRepository, times(1)).findByTenantIdAndAppId(TENANT, APP);
    }

    @Test
    void applicationWithoutPolicyAllowsWithoutTouchingRedis() {
        when(policyRepository.findByTenantIdAndAppId(TENANT, APP)).thenReturn(null);

        ClientAuthenticationSecurityGuard.ClientAuthDecision decision = guard.allows(TENANT, APP, "10.0.0.1");
        guard.recordFailure(decision);
        guard.reset(decision);

        assertTrue(decision.allowed());
        verify(policyRepository, times(1)).findByTenantIdAndAppId(TENANT, APP);
        verify(redisOps, times(0)).getStringRedisTemplate();
        verify(redisOps, times(0)).del(anyString());
    }

    @Test
    void decisionIsRequiredForRecordAndReset() {
        assertThrows(IllegalArgumentException.class, () -> guard.recordFailure(null));
        assertThrows(IllegalArgumentException.class, () -> guard.reset(null));
    }

    private void policyConfigured() {
        when(policyRepository.findByTenantIdAndAppId(TENANT, APP)).thenReturn(new ApplicationSecurityPolicy()
                .setTenantId(TENANT)
                .setAppId(APP)
                .setClientAuthMaxAttempts(5)
                .setCredentialAuthMaxAttempts(5)
                .setAttemptWindowSeconds(900)
                .setLockDurationSeconds(900));
    }
}
