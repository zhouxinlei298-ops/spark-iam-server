package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import org.jspecify.annotations.NonNull;

/**
 * Authenticated身份快照Mapper 接口。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-23 17:00:32
 */
public final class AuthenticatedIdentitySnapshotMapper {

    /**
     * 映射。
     *
     * @param identity 身份参数
     * @return 处理结果
     */
    public AuthenticatedIdentity map(AuthenticatedIdentitySnapshot identity) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        identity.getAttributes().forEach((key, raw) -> attributes.put(key, coerceJsonValue(raw)));
        attributes.put("userType", identity.getAttributes().get("user_type"));
        attributes.put("userTypeName", identity.getAttributes().get("user_type_name"));
        Map<String, Object> claims = getClaims(identity);
        if (identity.getEmailVerified() != null) {
            claims.put("email_verified", identity.getEmailVerified());
        }
        if (identity.getPhoneNumberVerified() != null) {
            claims.put("phone_number_verified", identity.getPhoneNumberVerified());
        }
        claims.put("userType", identity.getAttributes().get("user_type"));
        claims.put("userTypeName", identity.getAttributes().get("user_type_name"));
        claims.put("tenant_id", identity.getTenantId().getValue());

        IdentityPrincipal principal = new IdentityPrincipal(
                identity.getSubjectId().getValue(), identity.getUsername(), identity.getDisplayName(),
                identity.getEmail(), identity.getTenantId().getValue(), Collections.unmodifiableMap(attributes));
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.unmodifiableMap(claims), identity.getCredentialGeneration());
    }

    /**
     * JSON / JSON_LIST 类型的扩展属性在 sys_user_attribute 中以字符串形式存储，
     * 此处将形如 {@code {...}} 或 {@code [...]} 的值解析为对象/数组，使令牌声明携带正确结构而非转义字符串。
     */
    static Object coerceJsonValue(String value) {
        if (value == null || value.length() < 2) {
            return value;
        }
        char first = value.charAt(0);
        if (first == '{' || first == '[') {
            try {
                return JsonUtils.getJson().toJavaObject(value, Object.class);
            } catch (Exception ignored) {
                return value;
            }
        }
        return value;
    }

    private @NonNull Map<String, Object> getClaims(AuthenticatedIdentitySnapshot identity) {
        Map<String, Object> claims = new LinkedHashMap<>();
        putIfNotBlank(claims, "preferred_username", identity.getUsername());
        putIfNotBlank(claims, "name", identity.getName());
        putIfNotBlank(claims, "email", identity.getEmail());
        putIfNotBlank(claims, "phone_number", identity.getPhoneNumber());
        putIfNotBlank(claims, "nickname", identity.getNickname());
        putIfNotBlank(claims, "picture", identity.getAvatar());
        putIfNotBlank(claims, "gender", identity.getGender());
        putIfNotBlank(claims, "birthdate", identity.getBirthdate());
        putIfNotBlank(claims, "address", identity.getAddress());
        return claims;
    }

    private void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            target.put(key, value);
        }
    }
}
