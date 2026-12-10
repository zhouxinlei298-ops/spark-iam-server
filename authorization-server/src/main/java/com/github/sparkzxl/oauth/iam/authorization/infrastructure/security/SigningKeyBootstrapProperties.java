package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 签名密钥首次引导（bootstrap）配置，前缀 {@code spark.iam.authorization-server.signing-key.bootstrap}。
 * </p>
 *
 * <p>设计依据见 0006 第 4 节：引导只在「managed=true 且库内无 ACTIVE」时由数据库托管
 * provider 工厂触发一次；{@code managed.enabled=false} 时本配置段不参与任何运行期行为。
 * {@code source=auto} 只做推导、永不生成；{@code generated} 仅新环境显式选择。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.authorization-server.signing-key.bootstrap")
@Component
public class SigningKeyBootstrapProperties {

    /** 引导源 auto（默认，按 jwk-file → classpath jwk-set-file 顺序推导，永不生成）。 */
    public static final String SOURCE_AUTO = "auto";
    /** 引导源：环境专属单键私有 JWK 绝对路径。 */
    public static final String SOURCE_JWK_FILE = "jwk-file";
    /** 引导源：jwk-set-file 的首键（存量环境一次性迁移）。 */
    public static final String SOURCE_JWK_SET_FILE = "jwk-set-file";
    /** 引导源：程序生成（仅新环境、仅显式选择）。 */
    public static final String SOURCE_GENERATED = "generated";

    /** 引导源：auto | jwk-file | jwk-set-file | generated，默认 auto。 */
    private String source = SOURCE_AUTO;
    /** 环境专属单键私有 JWK 绝对路径；auto 且非空时优先使用。 */
    private String jwkFile;
    /** 是否允许从 classpath 的 jwk-set-file 取源（默认 false；仅存量迁移环境显式开启）。 */
    private boolean allowClasspathSource;
    /** 程序生成引导配置。 */
    private Generated generated = new Generated();
    /** 引导审计原因码，默认 BOOTSTRAP_INITIAL；generated 引导使用 BOOTSTRAP_GENERATED。 */
    private String reasonCode = "BOOTSTRAP_INITIAL";

    /**
     * 程序生成引导参数（source=generated 时使用；auto 永不触发生成）。
     */
    @Setter
    @Getter
    public static class Generated {
        /** 生成算法，默认 RS256（可选 ES256）。 */
        private String algorithm = "RS256";
        /** RSA 密钥长度，默认 2048；EC 算法忽略该值。 */
        private int keySize = 2048;
        /** 生成 kid 前缀，默认含环境标识；最终 kid 为 {@code <kid-prefix>-<yyyyMMddHHmmss>}。 */
        private String kidPrefix = "iam";
    }
}
