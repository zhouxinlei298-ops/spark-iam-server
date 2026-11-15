package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;

import com.warrenstrange.googleauth.ICredentialRepository;
import java.util.List;

/**
 * <p>
 * 拒绝按用户名解析 TOTP secret 的凭据仓库。
 * </p>
 * <p>
 * 迁移后 TOTP secret 只从用户附加验证凭据表按凭据读取，并统一通过
 * {@link TotpProvider#verifyBySecret(String, int)} 校验，不再提供按用户名查询的入口。因此：
 * </p>
 * <ul>
 *   <li>{@link #getSecretKey(String)} 始终返回 null，使历史按用户名校验路径 fail-closed；</li>
 *   <li>{@link #saveUserCredentials(String, String, int, List)} 直接拒绝，避免绑定 secret 被静默丢弃，
 *       绑定写入必须走附加验证凭据表。</li>
 * </ul>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class PerCredentialSecretRepository implements ICredentialRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public String getSecretKey(String userId) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveUserCredentials(String userId, String secretKey, int validationCode, List<Integer> scratchCodes) {
        throw new IllegalStateException("TOTP enrollment must persist through the verification credential store");
    }
}
