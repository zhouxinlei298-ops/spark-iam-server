package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.iam.server.jwk.AuthorizationServerJwkSource;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.DatabaseManagedSigningKeyProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.FileManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedAuthorizationServerJwkSource;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedSigningKeyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyBootstrapProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyBootstrapper;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyGenerator;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.github.sparkzxl.core.spring.SpringContextUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

/**
 * <p>
 * 签名密钥装配：{@code key-mode=provided} 下只提供"宿主给定密钥"这一条路径，不做 classpath 或生成密钥兜底。
 * </p>
 *
 * <p>两条互斥分支：</p>
 * <ul>
 *   <li>{@code spark.iam.authorization-server.signing-key.managed.enabled=false}：文件托管的
 *       {@link ManagedAuthorizationServerJwkProvider} 与 {@link AuthorizationServerJwkSource}；</li>
 *   <li>{@code ...managed.enabled=true}：数据库托管密钥（{@link DatabaseManagedSigningKeyProvider}）与
 *       {@link AuthorizationServerJwkSource}。</li>
 * </ul>
 *
 * <p>原 {@code SparkIamAuthorizationServerConfiguration} 与
 * {@code ManagedAuthorizationServerJwkConfiguration} 各只描述上述分支的一半，合并后同一处即可看出
 * "哪种模式装配哪个 provider 与 jwk source"。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 15:30:00
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSigningKeyConfiguration implements ApplicationContextAware {

    /**
     * 提前绑定框架静态上下文。
     *
     * <p>数据库托管分支的引导在容器 refresh 中段产生写库副作用（0006 P0 装配期权衡），
     * sparkzxl-mybatis 的 MetaDataHandler 会在 insert 填充期经 {@link SpringContextUtils}
     * 懒取 UidGenerator；该静态上下文通常由自身 bean 回调延迟注入，早于本工厂时会导致
     * 引导期 insert 抛 NullPointerException。Aware 回调先于工厂方法执行，此处幂等预绑定。</p>
     *
     * @param applicationContext 当前应用上下文
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        // SpringContextUtils 的 setter 为实例方法（Aware 持有器）；静态字段一经绑定不再变更，此处幂等预绑定
        if (SpringContextUtils.getApplicationContext() == null) {
            new SpringContextUtils().setApplicationContext(applicationContext);
        }
    }


    /**
     * 非数据库托管模式下的文件密钥提供器。
     *
     * @param jwkSetFile JWK Set 文件位置
     * @return 文件托管 JWK 提供器
     */
    @Bean
    @ConditionalOnExpression("'${spark-iam.authorization-server.key-mode:}'.equals('provided') && !${spark.iam.authorization-server.signing-key.managed.enabled:false}")
    public ManagedAuthorizationServerJwkProvider managedAuthorizationServerJwkProvider(
            @Value("${spark.iam.authorization-server.signing-key.jwk-set-file}") String jwkSetFile) {
        return new FileManagedAuthorizationServerJwkProvider(jwkSetFile);
    }

    /**
     * 非数据库托管模式下的 JWK 源。
     *
     * @param managedAuthorizationServerJwkProvider 文件托管 JWK 提供器
     * @return 授权服务器 JWK 源
     */
    @Bean
    @ConditionalOnExpression("'${spark-iam.authorization-server.key-mode:}'.equals('provided') && !${spark.iam.authorization-server.signing-key.managed.enabled:false}")
    public AuthorizationServerJwkSource authorizationServerJwkSource(
            ManagedAuthorizationServerJwkProvider managedAuthorizationServerJwkProvider) {
        return new ManagedAuthorizationServerJwkSource(managedAuthorizationServerJwkProvider);
    }

    /**
     * 数据库托管模式下的签名密钥提供器。
     *
     * <p>构造前先执行一次首次引导（0006 P0）：库内无 ACTIVE 时从显式引导源导入并激活；
     * 引导幂等且 fail-closed，失败即阻断应用启动。{@code managed.enabled=false} 时本工厂
     * 不装配、引导器不创建、无任何副作用。</p>
     *
     * @param repository            签名密钥仓储
     * @param properties            托管密钥属性
     * @param bootstrapProperties   引导配置（managed=false 时不参与任何行为）
     * @param jwkSetFile            托管 JWK Set 位置（jwk-set-file 引导源读取对象）
     * @param serverProperties      SparkIAM 授权服务器配置
     * @param resourceLoader        Spring 资源加载器（解析 classpath 引导源）
     * @param auditPublishers       审计发布器提供方
     * @param referenceHashers      审计 opaque 引用器提供方
     * @param meterRegistryProvider 指标注册表提供方
     * @return 数据库托管签名密钥提供器
     */
    @Bean
    @ConditionalOnExpression("'${spark-iam.authorization-server.key-mode:}'.equals('provided') && ${spark.iam.authorization-server.signing-key.managed.enabled:false}")
    public DatabaseManagedSigningKeyProvider databaseManagedSigningKeyProvider(IamSignKeyRepository repository,
                                                                               ManagedSigningKeyProperties properties,
                                                                               SigningKeyBootstrapProperties bootstrapProperties,
                                                                               @Value("${spark.iam.authorization-server.signing-key.jwk-set-file}") String jwkSetFile,
                                                                               IamAuthorizationServerProperties serverProperties,
                                                                               ResourceLoader resourceLoader,
                                                                               ObjectProvider<IamAuditEventPublisher> auditPublishers,
                                                                               ObjectProvider<SecurityAuditReferenceHasher> referenceHashers,
                                                                               ObjectProvider<MeterRegistry> meterRegistryProvider) {
        SigningKeyBootstrapper bootstrapper = new SigningKeyBootstrapper(repository, bootstrapProperties,
                jwkSetFile, resourceLoader, auditPublishers, referenceHashers, properties,
                new SigningKeyGenerator(), meterRegistryProvider);
        bootstrapper.bootstrapIfNeeded(serverProperties.getIssuer());
        return new DatabaseManagedSigningKeyProvider(repository, serverProperties.getIssuer(),
                properties.requirePrivateKeyRoot());
    }

    /**
     * 数据库托管模式下的 JWK 源。
     *
     * @param provider 数据库托管签名密钥提供器
     * @return 授权服务器 JWK 源
     */
    @Bean
    @ConditionalOnExpression("'${spark-iam.authorization-server.key-mode:}'.equals('provided') && ${spark.iam.authorization-server.signing-key.managed.enabled:false}")
    public AuthorizationServerJwkSource managedDatabaseAuthorizationServerJwkSource(
            DatabaseManagedSigningKeyProvider provider) {
        return new ManagedAuthorizationServerJwkSource(provider);
    }
}