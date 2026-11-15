package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.core.exception.IamInvalidArgumentException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.util.StringUtils;
import com.github.sparkzxl.iam.sso.SubjectIndexKey;
import com.github.sparkzxl.iam.sso.SubjectIndexKeyResolver;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.TenantSubjectIndexKeyFactory;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo SSO 主体索引键解析器
 * </p>
 * <p>
 * 在 Apollo 宿主边界内把租户与用户主体合成为不透明键，避免 SparkIAM 理解 Apollo 租户模型。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 10:10:00
 */
@Component
public class ApolloSsoSubjectIndexKeyResolver implements SubjectIndexKeyResolver, TenantSubjectIndexKeyFactory {

    /**
     * 解析认证身份对应的不透明主体索引键
     *
     * @param identity 已认证身份
     * @return 主体索引键
     */
    @Override
    public SubjectIndexKey resolve(AuthenticatedIdentity identity) {
        if (identity == null || identity.principal() == null) {
            throw new IamInvalidArgumentException("identity and identity principal must not be null");
        }
        return resolve(identity.principal().tenantId(), identity.principal().subject());
    }

    /**
     * 解析租户用户对应的不透明主体索引键
     *
     * @param tenantId 租户 ID
     * @param subject  用户主体 ID
     * @return 主体索引键
     * @throws IamInvalidArgumentException tenantId 或 subject 为空时抛出
     */
    public SubjectIndexKey create(String tenantId, String subject) {
        return resolve(tenantId, subject);
    }

    /**
     * 解析租户用户对应的不透明主体索引键
     *
     * @param tenantId 租户 ID
     * @param subject  用户主体 ID
     * @return 主体索引键
     * @throws IamInvalidArgumentException tenantId 或 subject 为空时抛出
     */
    public SubjectIndexKey resolve(String tenantId, String subject) {
        if (StringUtils.isBlank(tenantId) || StringUtils.isBlank(subject)) {
            throw new IamInvalidArgumentException("tenantId and subject must not be blank");
        }
        String canonical = tenantId.length() + ":" + tenantId + subject;
        return SubjectIndexKey.of(sha256(canonical));
    }

    /**
     * 计算规范输入的 SHA-256 摘要
     *
     * @param value 规范输入
     * @return 十六进制摘要
     */
    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) {
                result.append(Character.forDigit((item >> 4) & 0x0f, 16));
                result.append(Character.forDigit(item & 0x0f, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }
}
