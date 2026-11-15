package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsCodeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短信编码服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class SmsCodeServiceImplTest {

    @Mock
    private RedisOps redisOps;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void consumesMatchingCodeAtomically() {
        when(redisOps.getRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq("123456"))).thenReturn(1L);

        assertThatCode(() -> service().checkVerificationCode("13800000000", "123456",
                SmsTemplateEnum.LOGIN)).doesNotThrowAnyException();

        verify(redisTemplate).execute(any(RedisScript.class), anyList(), eq("123456"));
        verify(redisOps, never()).del(any(String.class));
    }

    @Test
    void doesNotConsumeWhenCodeDoesNotMatch() {
        when(redisOps.getRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq("654321"))).thenReturn(0L);
        when(redisOps.get(any(String.class), eq(false))).thenReturn("123456");

        assertThatThrownBy(() -> service().checkVerificationCode("13800000000", "654321",
                SmsTemplateEnum.LOGIN)).isInstanceOf(SmsCodeException.class);

        verify(redisTemplate).execute(any(RedisScript.class), anyList(), eq("654321"));
        verify(redisOps, never()).del(any(String.class));
    }

    @Test
    void treatsConsumedOrExpiredCodeAsUnavailableAfterAtomicMiss() {
        when(redisOps.getRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq("123456"))).thenReturn(0L);
        when(redisOps.get(any(String.class), eq(false))).thenReturn(null);

        assertThatThrownBy(() -> service().checkVerificationCode("13800000000", "123456",
                SmsTemplateEnum.LOGIN)).isInstanceOf(SmsCodeException.class);
    }

    private SmsCodeService service() {
        return new SmsCodeServiceImpl(redisOps);
    }
}
