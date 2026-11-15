package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.authentication.AuthenticationEvidence;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * <p>
 * 构造不携带原始 proof 的主体认证证据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:20:00
 */
public final class AuthenticationEvidenceFactory {

    private AuthenticationEvidenceFactory() {
    }

    /**
     * 构造密码认证证据。
     *
     * @param identity   已认证身份
     * @param tenantId   租户 ID
     * @param clientId   客户端 ID
     * @param verifiedAt 认证时间
     * @return 认证证据
     */
    public static AuthenticationEvidence password(AuthenticatedIdentity identity,
                                                  String tenantId,
                                                  String clientId,
                                                  Instant verifiedAt) {
        return evidence(AuthenticationMethod.PASSWORD, identity, tenantId, clientId, verifiedAt,
                "urn:spark-iam:acr:pwd", set("pwd"));
    }

    /**
     * 构造 Passkey 认证证据。
     *
     * <p>不再声明机制级 ACR：对外等级统一由 {@code AcrLevel} 按可信因子证据推导，
     * 避免"声明值"与"推导值"两套来源。{@code amr} 保留 {@code webauthn/phr} 与用户验证标记，
     * 供因子收敛判断（未做用户验证只计持有因子）。</p>
     *
     * @param identity     已认证身份
     * @param tenantId     租户 ID
     * @param clientId     客户端 ID
     * @param verifiedAt   认证时间
     * @param userVerified 是否通过用户验证
     * @return 认证证据
     */
    public static AuthenticationEvidence passkey(AuthenticatedIdentity identity, String tenantId,
                                                 String clientId, Instant verifiedAt, boolean userVerified) {
        Set<String> amr = new LinkedHashSet<>();
        amr.add("webauthn");
        amr.add("phr");
        if (userVerified) amr.add("user");
        return evidence(AuthenticationMethod.PASSKEY, identity, tenantId, clientId, verifiedAt, null, amr);
    }

    /**
     * 构造社交登录认证证据。
     *
     * <p>联合身份不由本地验证因子，因此不声明 ACR：只保留 {@code amr=social}，
     * 避免对外发出未登记的等级 URN。</p>
     *
     * @param identity   已认证身份
     * @param tenantId   租户 ID
     * @param clientId   客户端 ID
     * @param verifiedAt 认证时间
     * @return 认证证据
     */
    public static AuthenticationEvidence social(AuthenticatedIdentity identity, String tenantId,
                                                String clientId, Instant verifiedAt) {
        return evidence(AuthenticationMethod.SOCIAL, identity, tenantId, clientId, verifiedAt,
                null, set("social"));
    }

    private static AuthenticationEvidence evidence(AuthenticationMethod method, AuthenticatedIdentity identity,
                                                   String tenantId, String clientId, Instant verifiedAt,
                                                   String acr, Set<String> amr) {
        return new AuthenticationEvidence(method, identity, tenantId, clientId, verifiedAt, acr, amr);
    }

    private static Set<String> set(String value) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Collections.singletonList(value)));
    }
}
