package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssSealedCredentialMapper;
import com.github.sparkzxl.security.keyring.api.OssCredentialSealer;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 集群共享的OSS凭据密文存储；材料仅由密钥环持有。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
public class OssSealedCredentialStore implements OssSecretResolver {

    private static final int MAX_ENVELOPE_LENGTH = 16384;

    private static final String REFERENCE_PATTERN = "sealed:[0-9a-f]{32}";

    private final OssSealedCredentialMapper credentialMapper;

    private final OssCredentialSealer sealer;

    private final ObjectMapper mapper =
            new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    /**
     * 装配凭据密文持久化及用途约束的加密服务。
     *
     * @param credentialMapper 凭据密文持久化边界
     * @param sealer           OSS凭据专用密钥环服务
     */
    public OssSealedCredentialStore(
            OssSealedCredentialMapper credentialMapper, OssCredentialSealer sealer) {
        this.credentialMapper = credentialMapper;
        this.sealer = sealer;
    }

    /**
     * 在配置管理事务内登记不可变密文，回滚由数据库统一处理。
     *
     * @param credentials 仅在进程内使用的服务账号凭据
     * @return 不包含明文凭据的密封引用
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String save(OssCredentials credentials) {
        String reference = "sealed:" + UUID.randomUUID().toString().replace("-", "");
        if (credentials == null) {
            throw new OssCredentialException(OssErrorCodeEnum.CREDENTIAL_INVALID_INPUT);
        }
        OssErrorCodeEnum failureCode = OssErrorCodeEnum.CREDENTIAL_SERIALIZATION_FAILED;
        try {
            Map<String, String> document = new LinkedHashMap<>();
            document.put("reference", reference);
            document.put("accessKey", credentials.getAccessKey());
            document.put("secretKey", credentials.getSecretKey());
            String plaintext = mapper.writeValueAsString(document);
            failureCode = OssErrorCodeEnum.CREDENTIAL_ENCRYPTION_FAILED;
            String envelope = sealer.encrypt(plaintext);
            if (envelope == null || envelope.length() > MAX_ENVELOPE_LENGTH) {
                throw new OssCredentialException(OssErrorCodeEnum.CREDENTIAL_INVALID_ENVELOPE);
            }
            failureCode = OssErrorCodeEnum.CREDENTIAL_DATABASE_WRITE_FAILED;
            if (credentialMapper.insertEnvelope(reference, envelope) != 1) {
                throw new IllegalStateException();
            }
            return reference;
        } catch (OssCredentialException failure) {
            throw failure;
        } catch (SecurityKeyException failure) {
            throw new OssCredentialException(keyringCode(failure.code()));
        } catch (Exception failure) {
            throw new OssCredentialException(failureCode);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssCredentials resolve(String secretRef) {
        return read(secretRef);
    }

    /**
     * 按引用读取并认证，拒绝不存在、篡改及跨引用替换的密文。
     *
     * @param reference 完整密封凭据引用
     * @return 认证后的服务账号凭据，禁止记录或返回管理面
     */
    public OssCredentials read(String reference) {
        if (reference == null || !reference.matches(REFERENCE_PATTERN)) {
            throw new OssCredentialException(OssErrorCodeEnum.CREDENTIAL_INVALID_REFERENCE);
        }
        OssErrorCodeEnum failureCode = OssErrorCodeEnum.CREDENTIAL_DATABASE_READ_FAILED;
        try {
            String envelope = credentialMapper.findEnvelope(reference);
            if (envelope == null) {
                failureCode = OssErrorCodeEnum.CREDENTIAL_RECORD_NOT_FOUND;
                throw new IllegalStateException();
            }
            if (envelope.length() > MAX_ENVELOPE_LENGTH) {
                failureCode = OssErrorCodeEnum.CREDENTIAL_INVALID_ENVELOPE;
                throw new IllegalStateException();
            }
            failureCode = OssErrorCodeEnum.CREDENTIAL_DECRYPTION_FAILED;
            String document = sealer.decrypt(envelope);
            failureCode = OssErrorCodeEnum.CREDENTIAL_INVALID_DOCUMENT;
            JsonNode root = mapper.readTree(document);
            if (root == null
                    || !root.isObject()
                    || root.size() != 3
                    || !reference.equals(root.path("reference").textValue())
                    || !root.path("accessKey").isTextual()
                    || !root.path("secretKey").isTextual()) {
                throw new IllegalStateException();
            }
            return new OssCredentials(
                    root.get("accessKey").textValue(), root.get("secretKey").textValue());
        } catch (SecurityKeyException failure) {
            // 仅保留密钥环受控分类，不附带材料或源异常。
            throw new OssCredentialException(keyringCode(failure.code()));
        } catch (Exception failure) {
            throw new OssCredentialException(failureCode);
        }
    }

    /**
     * 显式映射密钥环错误，避免枚举名称拼接改变外部错误契约。
     *
     * @param code 密钥环受控错误分类
     * @return 固定OSS凭据错误码
     */
    private OssErrorCodeEnum keyringCode(SecurityKeyException.Code code) {
        switch (code) {
            case MISSING:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_MISSING;
            case SOURCE_UNAVAILABLE:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_SOURCE_UNAVAILABLE;
            case SOURCE_ABSENT:
            case SYMLINK_COMPONENT:
            case NOT_REGULAR_FILE:
            case SIZE_LIMIT:
            case OWNER_MISMATCH:
            case HOME_OWNER_UNRESOLVABLE:
            case PERMISSION_TOO_OPEN:
            case UNSTABLE_SOURCE:
                // 文件来源细分分类对外部 OSS 契约仍归并为来源不可用，细节只留在日志。
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_SOURCE_UNAVAILABLE;
            case INVALID_FORMAT:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_INVALID_FORMAT;
            case INVALID_LENGTH:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_INVALID_LENGTH;
            case DISABLED:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_DISABLED;
            case DUPLICATE:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_DUPLICATE;
            case INVALID_CONFIGURATION:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_INVALID_CONFIGURATION;
            case CRYPTO_FAILURE:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_CRYPTO_FAILURE;
            default:
                return OssErrorCodeEnum.CREDENTIAL_KEYRING_INVALID_CONFIGURATION;
        }
    }

}
