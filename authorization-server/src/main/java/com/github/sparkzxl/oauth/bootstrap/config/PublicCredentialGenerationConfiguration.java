package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.user.CredentialGenerationLookup;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * 宿主在线世代校验的显式装配；默认不注册 Validator，也不启用真实撤销适配。
 * 开启后缺少权威 Lookup 必须启动失败，不能退回历史离线接受方式。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PublicCredentialGenerationProperties.class)
public class PublicCredentialGenerationConfiguration {
    /**
     * 将权威查询装配为严格在线校验器，供默认 SSO、令牌、内省、UserInfo 和管理入口消费。
     *
     * @param lookup 宿主权威在线查询，不提供缓存或容错放行替代
     * @return 对原始 tenant/subject/世代进行精确比较的校验器
     */
    @Bean
    @Conditional(OnlineGenerationEnabled.class)
    public CredentialGenerationValidator publicCredentialGenerationValidator(CredentialGenerationLookup lookup) {
        return new OnlineCredentialGenerationValidator(lookup);
    }

    /**
     * 条件阶段使用相同配置模型绑定开关，避免并行默认值或临时属性读取。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    public static final class OnlineGenerationEnabled implements Condition {
        /** {@inheritDoc} */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return Binder.get(context.getEnvironment())
                    .bind("spark.iam.public-account.credential-generation", PublicCredentialGenerationProperties.class)
                    .orElseGet(PublicCredentialGenerationProperties::new).isEnabled();
        }
    }
}
