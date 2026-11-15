package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.social.justauth.JustAuthSchemaCatalog;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 将经过协议校验的社交资料转换为可持久化的快照。
 *
 * <p>仅保存标准展示字段及明确允许的非敏感扩展字段；外部 subject、unionId、手机号、邮箱和
 * 任何凭据都不能进入 JSON 快照。外部 subject 由专用密文列保存，手机号和邮箱由数据保护投影
 * 保存；unionId 不是当前绑定键，因而不持久化。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@Component
public class SocialUserProfileSnapshotFactory {

    private static final int DEFAULT_PROFILE_SCHEMA_VERSION = 1;

    /**
     * 创建资料快照。
     *
     * @param profile 已完成协议校验的社交资料
     * @return 可安全写入 {@code sys_social_user} 的资料快照
     */
    public SocialUserProfileSnapshot create(SocialUserProfile profile) {
        Map<String, Object> additional = additionalAttributes(profile == null ? null : profile.attributes());
        int profileSchemaVersion = profileSchemaVersion(profile == null ? null : profile.attributes());
        String gender = firstText(additional, "gender", "sex");
        String location = location(additional);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("schemaVersion", profileSchemaVersion);
        putIfNotBlank(snapshot, "username", profile == null ? null : profile.username());
        putIfNotBlank(snapshot, "displayName", profile == null ? null : profile.displayName());
        putIfNotBlank(snapshot, "avatarUrl", profile == null ? null : profile.avatarUrl());
        putIfNotBlank(snapshot, "gender", gender);
        putIfNotBlank(snapshot, "location", location);
        if (!additional.isEmpty()) {
            snapshot.put("additional", additional);
        }
        String snapshotJson = JsonUtils.getJson().toJson(snapshot);
        String additionalJson = additional.isEmpty() ? null : JsonUtils.getJson().toJson(additional);
        return new SocialUserProfileSnapshot(profileSchemaVersion, gender, location, snapshotJson, additionalJson);
    }

    private int profileSchemaVersion(Map<String, Object> attributes) {
        if (attributes == null) {
            return DEFAULT_PROFILE_SCHEMA_VERSION;
        }
        Object value = attributes.get(JustAuthSchemaCatalog.PROFILE_SCHEMA_VERSION_ATTRIBUTE);
        if (value instanceof Number && ((Number) value).intValue() > 0) {
            return ((Number) value).intValue();
        }
        try {
            int parsed = Integer.parseInt(String.valueOf(value));
            return parsed > 0 ? parsed : DEFAULT_PROFILE_SCHEMA_VERSION;
        } catch (RuntimeException ignored) {
            return DEFAULT_PROFILE_SCHEMA_VERSION;
        }
    }

    private Map<String, Object> additionalAttributes(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (String key : JustAuthSchemaCatalog.persistentProfileAttributeKeys()) {
            Object value = attributes.get(key);
            if (value instanceof String && StringUtils.isNotBlank((String) value)) {
                result.put(key, StringUtils.abbreviate((String) value, 512));
            } else if (value instanceof Number || value instanceof Boolean) {
                result.put(key, value);
            }
        }
        return result.isEmpty() ? Collections.emptyMap() : result;
    }

    private String location(Map<String, Object> attributes) {
        String direct = firstText(attributes, "location", "locale");
        if (direct != null) {
            return direct;
        }
        StringBuilder result = new StringBuilder();
        for (String key : Arrays.asList("country", "province", "city")) {
            String value = firstText(attributes, key);
            if (value == null) {
                continue;
            }
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(value);
        }
        return result.length() == 0 ? null : result.toString();
    }

    private String firstText(Map<String, Object> attributes, String... keys) {
        for (String key : keys) {
            Object value = attributes.get(key);
            if (value != null && StringUtils.isNotBlank(String.valueOf(value))) {
                return StringUtils.abbreviate(String.valueOf(value), 512);
            }
        }
        return null;
    }

    private void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            target.put(key, value);
        }
    }

    /**
     * 可持久化的社交资料快照。
     *
     * @author zhouxinlei
     * @since 2026-08-21
     */
    public static final class SocialUserProfileSnapshot {

        private final int profileSchemaVersion;
        private final String gender;
        private final String location;
        private final String profileSnapshot;
        private final String additional;

        private SocialUserProfileSnapshot(int profileSchemaVersion, String gender, String location,
                                          String profileSnapshot, String additional) {
            this.profileSchemaVersion = profileSchemaVersion;
            this.gender = gender;
            this.location = location;
            this.profileSnapshot = profileSnapshot;
            this.additional = additional;
        }

        /**
         * 资料Schema版本。
         *
         * @return 受影响行数
         */
        public int profileSchemaVersion() {
            return profileSchemaVersion;
        }

        /**
         * 性别。
         *
         * @return 字符串结果
         */
        public String gender() {
            return gender;
        }

        /**
         * 位置。
         *
         * @return 字符串结果
         */
        public String location() {
            return location;
        }

        /**
         * 资料快照。
         *
         * @return 字符串结果
         */
        public String profileSnapshot() {
            return profileSnapshot;
        }

        /**
         * 新增itional。
         *
         * @return 字符串结果
         */
        public String additional() {
            return additional;
        }
    }
}
