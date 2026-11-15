package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import com.github.sparkzxl.security.keyring.api.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.nio.charset.StandardCharsets;

/**
 * 安全密钥环配置。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SecurityKeyringProperties.class)
public class SecurityKeyringConfiguration {
    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param properties  密钥登记与验证策略
     * @param environment 部署配置读取边界
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public RuntimeSecurityKeyRegistry runtimeSecurityKeyRegistry(
            SecurityKeyringProperties properties, Environment environment) {
        SecurityKeyMaterialRefResolver securityKeyMaterialRefResolver = new SecurityKeyMaterialRefResolver(environment, System::getenv);
        return new RuntimeSecurityKeyRegistry(properties, securityKeyMaterialRefResolver);
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public VerificationSecretCipher verificationSecretCipher(RuntimeSecurityKeyRegistry registry) {
        return new VerificationSecretCipher() {
            private final PurposeAesService service =
                    new PurposeAesService(
                            registry,
                            SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION,
                            "VerificationSecretCipher");

            /**
             * 按用途、record type 与 GLOBAL 作用域构造 AAD，生成新格式密文。
             *
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encrypt(String plaintext) {
                return service.encrypt(plaintext);
            }

            /**
             * 只解码 k1 新格式并按声明版本认证解密；旧格式和篡改输入失败关闭。
             *
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decrypt(String envelope) {
                return service.decrypt(envelope);
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return service.writeVersion();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public TenantEmailPasswordCipher tenantEmailPasswordCipher(
            RuntimeSecurityKeyRegistry registry) {
        return new TenantEmailPasswordCipher() {
            private final PurposeAesService service =
                    new PurposeAesService(
                            registry,
                            SecurityKeyPurpose.TENANT_EMAIL_PASSWORD_ENCRYPTION,
                            "TenantEmailPasswordCipher");

            /**
             * 按用途、record type 与 GLOBAL 作用域构造 AAD，生成新格式密文。
             *
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encrypt(String plaintext) {
                return service.encrypt(plaintext);
            }

            /**
             * 只解码 k1 新格式并按声明版本认证解密；旧格式和篡改输入失败关闭。
             *
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decrypt(String envelope) {
                return service.decrypt(envelope);
            }

            /** {@inheritDoc} */
            public int envelopeVersion(String envelope) {
                String[] parts = VersionedCryptoFormat.parse(envelope, 5);
                RuntimeSecurityKey key =
                        registry.requireForRead(
                                SecurityKeyPurpose.TENANT_EMAIL_PASSWORD_ENCRYPTION,
                                VersionedCryptoFormat.version(parts));
                VersionedCryptoFormat.requireId(key, parts[1]);
                return key.version();
            }

            /** {@inheritDoc} */
            public String decrypt(String envelope, String storedVersion) {
                if (!Integer.toString(envelopeVersion(envelope)).equals(storedVersion)) {
                    throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
                }
                return service.decrypt(envelope);
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return service.writeVersion();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public SocialSecretStoreCipher socialSecretStoreCipher(RuntimeSecurityKeyRegistry registry) {
        return new SocialSecretStoreCipher() {
            private final PurposeAesService service =
                    new PurposeAesService(
                            registry,
                            SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                            "SocialSecretStoreCipher");

            /**
             * 按用途、record type 与 GLOBAL 作用域构造 AAD，生成新格式密文。
             *
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encrypt(String plaintext) {
                return service.encrypt(plaintext);
            }

            /**
             * 只解码 k1 新格式并按声明版本认证解密；旧格式和篡改输入失败关闭。
             *
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decrypt(String envelope) {
                return service.decrypt(envelope);
            }

            /**
             * 将 provider 文档标识绑定到 SocialClientSecret record type 后加密。
             *
             * @param dataId 已校验命名空间的 provider secret 文档标识
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encryptClientSecret(String dataId, String plaintext) {
                return new PurposeAesService(
                        registry,
                        SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                        "SocialClientSecret:" + dataId)
                        .encrypt(plaintext);
            }

            /**
             * 在指定 provider 文档的 AAD 下认证解密，拒绝文档之间的密文替换。
             *
             * @param dataId 已校验命名空间的 provider secret 文档标识
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decryptClientSecret(String dataId, String envelope) {
                return new PurposeAesService(
                        registry,
                        SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                        "SocialClientSecret:" + dataId)
                        .decrypt(envelope);
            }

            /**
             * 在 SocialSubject record type 下保护上游 subject。
             *
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encryptSubject(String plaintext) {
                return new PurposeAesService(
                        registry,
                        SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                        "SocialSubject")
                        .encrypt(plaintext);
            }

            /**
             * 只接受 SocialSubject AAD 的版本化密文，拒绝 client-secret 密文替换。
             *
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decryptSubject(String envelope) {
                return new PurposeAesService(
                        registry,
                        SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                        "SocialSubject")
                        .decrypt(envelope);
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return service.writeVersion();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public OssCredentialSealer ossCredentialSealer(RuntimeSecurityKeyRegistry registry) {
        return new OssCredentialSealer() {
            private final PurposeAesService service =
                    new PurposeAesService(
                            registry,
                            SecurityKeyPurpose.OSS_CREDENTIAL_SEALING,
                            "OssCredentialSealer");

            /**
             * 按用途、record type 与 GLOBAL 作用域构造 AAD，生成新格式密文。
             *
             * @param plaintext 仅在进程内处理的待保护明文
             * @return 带 keyId 与版本的 AES-GCM envelope
             */
            public String encrypt(String plaintext) {
                return service.encrypt(plaintext);
            }

            /**
             * 只解码 k1 新格式并按声明版本认证解密；旧格式和篡改输入失败关闭。
             *
             * @param envelope 带 keyId 和版本的新格式密文
             * @return 认证后的明文；不得写入日志
             */
            public String decrypt(String envelope) {
                return service.decrypt(envelope);
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return service.writeVersion();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public AuditReferenceHasher auditReferenceHasher(RuntimeSecurityKeyRegistry registry) {
        return new AuditReferenceHasher() {
            /**
             * 以用途的当前写入版本计算 k1 格式 HMAC 引用。
             *
             * @param value 待计算引用的稳定标识；不得写入日志
             * @return 带 keyId 与版本的 HMAC 引用
             */
            public String hash(String value) {
                if (value == null || value.trim().isEmpty()) {
                    throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
                }
                return new HmacSha256OutputCodec()
                        .sign(
                                registry.requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC),
                                value.trim().getBytes(StandardCharsets.UTF_8));
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return registry.requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC).version();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public SocialSubjectHasher socialSubjectHasher(RuntimeSecurityKeyRegistry registry) {
        return new SocialSubjectHasher() {
            /**
             * 以用途的当前写入版本计算 k1 格式 HMAC 引用。
             *
             * @param value 待计算引用的稳定标识；不得写入日志
             * @return 带 keyId 与版本的 HMAC 引用
             */
            public String hash(String value) {
                if (value == null || value.trim().isEmpty()) {
                    throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
                }
                return new HmacSha256OutputCodec()
                        .sign(
                                registry.requireForWrite(SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC),
                                value.getBytes(StandardCharsets.UTF_8));
            }

            /**
             * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
             *
             * @return 新写入的正整数版本
             */
            public int writeVersion() {
                return registry.requireForWrite(SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC).version();
            }
        };
    }

    /**
     * 装配对应用途的受控密码服务，业务调用方不接触材料。
     *
     * @param registry 仅供密码基础设施使用的运行期密钥注册表
     * @return 用途约束的密码服务或只读契约结果
     */
    @Bean
    public BffTenantContextSigner bffTenantContextSigner(RuntimeSecurityKeyRegistry registry) {
        return new KeyringBffTenantContextSigner(registry);
    }
}
