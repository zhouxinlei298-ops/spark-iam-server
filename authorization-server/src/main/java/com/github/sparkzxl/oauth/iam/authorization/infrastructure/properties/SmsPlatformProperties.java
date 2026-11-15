package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import com.github.sparkzxl.sms.autoconfigure.SmsProperties;
import lombok.Data;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsPlatformEnum;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * 短信平台
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-09 15:14
 */
@Data
@ConfigurationProperties(prefix = SmsProperties.PREFIX)
public class SmsPlatformProperties {

    private SmsPlatformEnum platform = SmsPlatformEnum.NATIVE;
}
