package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import cn.hutool.core.text.StrFormatter;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Collections;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsCodeException;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsErrorCode;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * 验证码 服务实现类
 *
 * @author zhouxinlei
 * @since 2023-06-06 16:48:47
 */
@Slf4j
@Component
public class SmsCodeServiceImpl implements SmsCodeService {

    private static final RedisScript<Long> CONSUME_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "return redis.call('del', KEYS[1]) else return 0 end", Long.class);

    private final RedisOps redisOps;

    /**
     * SmsCodeServiceImpl构造器。
     *
     * @param redisOps redisOps参数
     */
    public SmsCodeServiceImpl(RedisOps redisOps) {
        this.redisOps = redisOps;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean checkVerificationCode(String username, String code, SmsTemplateEnum smsTypeEnum) {
        String tenantId = RequestLocalContextHolder.getTenantId();
        String cacheKey = StrFormatter.format(OauthConstant.SMS_CODE_CACHE_KEY, tenantId, username, smsTypeEnum.name());
        Long consumed = redisOps.getRedisTemplate().execute(CONSUME_SCRIPT,
                Collections.singletonList(cacheKey), code);
        if (Long.valueOf(1L).equals(consumed)) {
            return true;
        }
        String verificationCode = redisOps.get(cacheKey, false);
        if (StringUtils.isEmpty(verificationCode)) {
            throw new SmsCodeException(SmsErrorCode.SMS_CODE_TIMEOUT_ERROR);
        }
        throw new SmsCodeException(SmsErrorCode.SMS_CODE_MATCH_ERROR);
    }
}
