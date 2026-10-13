package org.apollo.oauth.administration.protection.infrastructure.adapter;

import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptorResolver;
import org.apollo.oauth.administration.protection.domain.model.LegacyValueSource;
import org.apollo.oauth.administration.protection.infrastructure.config.HistoricalProtectedFieldMigrationProperties;
import org.apollo.protection.api.model.LegacyDecryptResult;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.operation.ProtectionOperationGateway;
import org.apollo.protection.sdk.operation.ProtectionOperations;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 历史受保护字段值解密器注册表
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
@Component
public class LegacyProtectedValueDecryptorRegistry implements LegacyProtectedValueDecryptorResolver {

    private static final String UCSDB_SOURCE = "UCSDB";
    private static final String ENVELOPE_SOURCE = "ENVELOPE";

    private final LegacyValueSource legacySource;
    private final ProtectionOperationGateway protectionOperationGateway;

    /**
     * 创建历史受保护字段值解密器注册表
     *
     * @param properties                 历史迁移配置
     * @param protectionOperationGateway 数据保护统一端点，通过受控命令解密历史密文
     * @throws IllegalArgumentException 迁移配置不完整时抛出
     */
    public LegacyProtectedValueDecryptorRegistry(HistoricalProtectedFieldMigrationProperties properties,
                                                 ProtectionOperationGateway protectionOperationGateway) {
        if (properties == null || properties.getLegacySource() == null) {
            throw new IllegalArgumentException("historical migration configuration is required");
        }
        this.legacySource = properties.getLegacySource();
        this.protectionOperationGateway = protectionOperationGateway;
    }

    /**
     * 获取字段对应的历史值解密器
     *
     * @param descriptor 保护字段描述符
     * @return 历史值解密器
     * @throws IllegalArgumentException 保护字段描述符为空时抛出
     * @throws IllegalStateException    历史值来源不受支持或保护客户端不可用时抛出
     */
    @Override
    public LegacyProtectedValueDecryptor require(ProtectionDescriptor descriptor) {
        if (descriptor == null) {
            throw new IllegalArgumentException("protection descriptor is required");
        }
        if (legacySource == LegacyValueSource.PLAINTEXT) {
            return new PlaintextLegacyProtectedValueDecryptor(descriptor.getOwnerType(), descriptor.getFieldCode());
        }
        if (legacySource == LegacyValueSource.UCSDB) {
            if (protectionOperationGateway == null) {
                throw new IllegalStateException("data protection gateway is unavailable for legacy decryption");
            }
            return new UcsdbFieldLegacyProtectedValueDecryptor(descriptor.getOwnerType(), descriptor.getFieldCode(),
                    protectionOperationGateway);
        }
        if (legacySource == LegacyValueSource.ENVELOPE) {
            if (protectionOperationGateway == null) {
                throw new IllegalStateException("data protection gateway is unavailable for legacy decryption");
            }
            return new EnvelopeFieldLegacyProtectedValueDecryptor(descriptor.getOwnerType(), descriptor.getFieldCode(),
                    protectionOperationGateway);
        }
        throw new IllegalStateException("unsupported historical protected value source");
    }

    /**
     * PlaintextLegacy保护值Decryptor。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class PlaintextLegacyProtectedValueDecryptor implements LegacyProtectedValueDecryptor {
        private final String ownerType;
        private final String fieldCode;

        private PlaintextLegacyProtectedValueDecryptor(String ownerType, String fieldCode) {
            this.ownerType = ownerType;
            this.fieldCode = fieldCode;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String ownerType() {
            return ownerType;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String fieldCode() {
            return fieldCode;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String source() {
            return "PLAINTEXT";
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String decrypt(String legacyCiphertext) {
            return legacyCiphertext;
        }
    }

    /**
     * Ucsdb字段Legacy保护值Decryptor。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class UcsdbFieldLegacyProtectedValueDecryptor implements LegacyProtectedValueDecryptor {
        private final String ownerType;
        private final String fieldCode;
        private final ProtectionOperationGateway protectionOperationGateway;

        private UcsdbFieldLegacyProtectedValueDecryptor(String ownerType, String fieldCode,
                                                        ProtectionOperationGateway protectionOperationGateway) {
            this.ownerType = ownerType;
            this.fieldCode = fieldCode;
            this.protectionOperationGateway = protectionOperationGateway;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String ownerType() {
            return ownerType;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String fieldCode() {
            return fieldCode;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String source() {
            return UCSDB_SOURCE;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String decrypt(String legacyCiphertext) {
            LegacyDecryptResult result = protectionOperationGateway.execute(ProtectionOperations.legacyDecrypt(
                    UCSDB_SOURCE, legacyCiphertext, "HISTORICAL_FIELD_MIGRATION"));
            if (result == null || StringUtils.isBlank(result.getPlaintext())) {
                throw new IllegalStateException("legacy decryption returned no plaintext");
            }
            return result.getPlaintext();
        }
    }

    /**
     * Envelope字段Legacy保护值Decryptor。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class EnvelopeFieldLegacyProtectedValueDecryptor implements LegacyProtectedValueDecryptor {
        private final String ownerType;
        private final String fieldCode;
        private final ProtectionOperationGateway protectionOperationGateway;

        private EnvelopeFieldLegacyProtectedValueDecryptor(String ownerType, String fieldCode,
                                                           ProtectionOperationGateway protectionOperationGateway) {
            this.ownerType = ownerType;
            this.fieldCode = fieldCode;
            this.protectionOperationGateway = protectionOperationGateway;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String ownerType() {
            return ownerType;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String fieldCode() {
            return fieldCode;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String source() {
            return ENVELOPE_SOURCE;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String decrypt(String legacyCiphertext) {
            LegacyDecryptResult result = protectionOperationGateway.execute(ProtectionOperations.legacyDecrypt(
                    ENVELOPE_SOURCE, legacyCiphertext, "HISTORICAL_FIELD_RECOMPUTE"));
            if (result == null || StringUtils.isBlank(result.getPlaintext())) {
                throw new IllegalStateException("legacy decryption returned no plaintext");
            }
            return result.getPlaintext();
        }
    }
}
