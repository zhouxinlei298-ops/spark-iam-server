package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.alibaba.fastjson.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * Authenticated身份快照工厂。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
final class AuthenticatedIdentitySnapshotFactory {

    private AuthenticatedIdentitySnapshotFactory() {
    }

    static Optional<AuthenticatedIdentitySnapshot> from(User user, String maskedEmail, String maskedPhoneNumber) {
        if (user == null || user.getId() == null || !Boolean.TRUE.equals(user.getStatus())
                || StringUtils.isBlank(user.getTenantId())) {
            return Optional.empty();
        }
        Map<String, String> attributes = new LinkedHashMap<>();
        putIfNotBlank(attributes, "user_code", user.getUserCode());
        putIfNotBlank(attributes, "user_type", user.getUserType());
        putIfNotBlank(attributes, "user_type_name", user.getUserTypeName());
        putIfNotBlank(attributes, "rbac_model", user.getRbacModel());
        if (user.getOrganizationId() != null) {
            attributes.put("organization_id", String.valueOf(user.getOrganizationId()));
        }
        mergeCustomAttributes(attributes, user.getCustomData());
        return Optional.of(new AuthenticatedIdentitySnapshot(
                SubjectId.of(String.valueOf(user.getId())), TenantId.of(user.getTenantId()), user.getUsername(),
                user.getName(), displayName(user), maskedEmail, maskedPhoneNumber, user.getNickname(),
                user.getAvatar(), user.getGender(), user.getBirthdate(), user.getAddress(), user.getEmailVerified(),
                user.getPhoneNumberVerified(), attributes, user.getCredentialGeneration()));
    }

    /**
     * 合并 sys_user_attribute（经 sys_template/sys_template_field 定义）转化后的 customData 到扩展属性。
     * 固定列（user_code / user_type 等）优先保留，customData 仅补充尚未存在的键。
     */
    private static void mergeCustomAttributes(Map<String, String> attributes, JSONObject customData) {
        if (customData == null || customData.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> entry : customData.entrySet()) {
            if (StringUtils.isBlank(entry.getKey()) || attributes.containsKey(entry.getKey())) {
                continue;
            }
            Object value = entry.getValue();
            if (value != null) {
                String stringValue = String.valueOf(value);
                if (StringUtils.isNotBlank(stringValue)) {
                    attributes.put(entry.getKey(), stringValue);
                }
            }
        }
    }

    private static String displayName(User user) {
        return StringUtils.isNotBlank(user.getNickname()) ? user.getNickname() : user.getName();
    }

    private static void putIfNotBlank(Map<String, String> target, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            target.put(key, value);
        }
    }
}
