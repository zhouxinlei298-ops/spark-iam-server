package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.exception.NacosException;
import java.util.Optional;
import java.util.regex.Pattern;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialLoginSecretStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SocialLoginNacosSecretProperties;
import com.github.sparkzxl.security.keyring.api.SocialSecretStoreCipher;
import org.springframework.stereotype.Component;

/**
 * Nacos secret document 适配器；材料读取、AAD 和新格式由 social purpose 服务负责。
 *
 * <p>Data ID 命名空间继续由此边界校验，不接受旧格式密文，不输出文档内容。
 *
 * @author zhouxinlei
 * @see SocialSecretStoreCipher
 * @since 2026-10-07
 */
@Component
public class NacosSocialLoginSecretStore implements SocialLoginSecretStore {

    private static final Pattern PUBLIC_ID = Pattern.compile("[A-Za-z0-9_-]{1,80}");
    private static final String REFERENCE_PREFIX = "nacos:";
    private static final String REFERENCE_FIELD = "client-secret";
    private static final String FILE_SUFFIX = ".yaml";

    private final SocialSecretStoreCipher cipher;
    private final ConfigService configService;
    private final SocialLoginNacosSecretProperties properties;

    /**
     * 装配已存在的 Nacos document 适配器与新 purpose 服务。
     *
     * @param nacosConfigManager 已配置的 Nacos 客户端装配边界
     * @param properties         仅包含启用、命名空间和超时的配置
     * @param cipher             材料不可见的用途密码服务
     */
    public NacosSocialLoginSecretStore(
            NacosConfigManager nacosConfigManager,
            SocialLoginNacosSecretProperties properties,
            SocialSecretStoreCipher cipher) {
        this.configService = nacosConfigManager.getConfigService();
        this.properties = properties;
        this.cipher = cipher;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String storeClientSecret(String providerConfigPublicId, String clientSecret) {
        requireReady();
        if (clientSecret == null || clientSecret.trim().isEmpty() || clientSecret.length() > 4096) {
            throw new IllegalArgumentException("Invalid social login client secret");
        }
        String dataId = dataId(providerConfigPublicId);
        try {
            if (!configService.publishConfig(
                    dataId,
                    properties.getGroup(),
                    encryptedContent(dataId, clientSecret),
                    "yaml")) {
                throw new IllegalStateException("Unable to store social login client secret");
            }
            return REFERENCE_PREFIX + dataId + "#" + REFERENCE_FIELD;
        } catch (NacosException exception) {
            throw new IllegalStateException(
                    "Unable to store social login client secret", exception);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<String> resolveClientSecret(String reference) {
        requireReady();
        String dataId = dataIdFromReference(reference);
        try {
            String content =
                    configService.getConfig(
                            dataId, properties.getGroup(), properties.getTimeoutMillis());
            if (content == null || content.trim().isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(decrypt(dataId, ciphertext(content)));
        } catch (NacosException exception) {
            throw new IllegalStateException(
                    "Unable to resolve social login client secret", exception);
        }
    }

    private String encryptedContent(String dataId, String clientSecret) {
        return "format: keyring-k1\n" + "ciphertext: " + encrypt(dataId, clientSecret) + "\n";
    }

    private String ciphertext(String content) {
        for (String line : content.split("\\r?\\n")) {
            if (line.startsWith("ciphertext: ")) {
                String value = line.substring("ciphertext: ".length()).trim();
                if (!value.isEmpty()) {
                    return value;
                }
            }
        }
        throw new IllegalStateException("Social login client secret payload is invalid");
    }

    private String encrypt(String dataId, String clientSecret) {
        return cipher.encryptClientSecret(dataId, clientSecret);
    }

    private String decrypt(String dataId, String encrypted) {
        return cipher.decryptClientSecret(dataId, encrypted);
    }

    private String dataIdFromReference(String reference) {
        if (reference == null || !reference.startsWith(REFERENCE_PREFIX)) {
            throw new IllegalArgumentException("Unsupported social login secret reference");
        }
        String[] parts = reference.substring(REFERENCE_PREFIX.length()).split("#", 2);
        if (parts.length != 2 || !REFERENCE_FIELD.equals(parts[1])) {
            throw new IllegalArgumentException("Unsupported social login secret reference");
        }
        String dataId = parts[0];
        String prefixWithSeparator = dataIdPrefixWithSeparator();
        if (!dataId.startsWith(prefixWithSeparator) || !dataId.endsWith(FILE_SUFFIX)) {
            throw new IllegalArgumentException("Unsupported social login secret reference");
        }
        String publicId =
                dataId.substring(
                        prefixWithSeparator.length(), dataId.length() - FILE_SUFFIX.length());
        if (!dataId.equals(dataId(publicId))) {
            throw new IllegalArgumentException("Unsupported social login secret reference");
        }
        return dataId;
    }

    private String dataId(String providerConfigPublicId) {
        if (providerConfigPublicId == null
                || !PUBLIC_ID.matcher(providerConfigPublicId).matches()) {
            throw new IllegalArgumentException(
                    "Invalid social login provider configuration identifier");
        }
        return dataIdPrefixWithSeparator() + providerConfigPublicId + FILE_SUFFIX;
    }

    /**
     * 数据ID前缀Separator。
     *
     * @return 字符串结果
     */
    private String dataIdPrefixWithSeparator() {
        String prefix = properties.getDataIdPrefix();
        if (prefix == null || prefix.isEmpty()) {
            throw new IllegalStateException(
                    "spark.iam.social-login.secret-store.nacos.data-id-prefix must not be empty");
        }
        return prefix.endsWith("-") ? prefix : prefix + "-";
    }

    private void requireReady() {
        if (!properties.isEnabled()) {
            throw new IllegalStateException("Nacos social login secret store is not enabled");
        }
    }
}
