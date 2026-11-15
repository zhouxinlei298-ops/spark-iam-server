package com.github.sparkzxl.oauth.administration.authentication.domain.model;

import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;

/**
 * WebAuthn RP 配置协议校验。
 *
 * <p>{@code tenant_passkey_config.origins} 是租户允许的 Passkey origin 唯一业务事实来源；
 * 本类型只校验字段形状、绝对 origin 以及 RP ID 与 origin 的从属关系，
 * 不从部署地址或前端登记派生业务许可。</p>
 * <p>授权服务部署在内网且不对外网暴露，origin 只要求是绝对 http(s) origin（无用户信息 / 路径 / 查询 / 片段），
 * 不在业务校验里强制 HTTPS，与 {@code DeploymentContract} 的部署地址口径一致；生产建议使用 HTTPS。
 * 浏览器是否允许该 origin 完成 WebAuthn ceremony 由浏览器安全上下文规则与租户配置共同决定。</p>
 *
 * @author zhouxinlei
 * @see <a target="_blank" href="https://www.w3.org/TR/webauthn-2/#dom-publickeycredentialrpentity-id">WebAuthn Level 2 - RP ID</a>
 * @since 2026-10-10
 */
public final class TenantPasskeyWebAuthnPolicy {

    private static final Pattern HOST_PATTERN =
            Pattern.compile("^[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?$|^[0-9a-f:.]+$");

    private TenantPasskeyWebAuthnPolicy() {
    }

    /**
     * 归一化 RP ID。
     *
     * @param value 数据库或保存命令中的 RP ID
     * @return 规范 RP ID
     */
    public static String normalizeRpId(String value) {
        return StringUtils.trimToEmpty(value).toLowerCase(Locale.ROOT);
    }

    /**
     * 归一化并去重 origin。
     *
     * @param values 保存命令中的 origin 集合
     * @return 保留声明顺序的精确 origin
     */
    public static List<String> normalizeOrigins(Collection<String> values) {
        Set<String> normalized = new LinkedHashSet<>();
        if (values != null) {
            for (String value : values) {
                String origin = StringUtils.trimToNull(value);
                if (origin != null) {
                    normalized.add(origin);
                }
            }
        }
        return CollectionsCompat.unmodifiableList(new ArrayList<>(normalized));
    }

    /**
     * 校验持久化前的 RP ID 与 origin 组合。
     *
     * @param rpId    WebAuthn RP ID
     * @param origins 精确 origin 集合（内网环境允许 HTTP）
     * @return 非法原因；合法时为空
     */
    public static Optional<String> invalidReason(String rpId, Collection<String> origins) {
        String normalizedRpId = normalizeRpId(rpId);
        if (!isValidRpId(normalizedRpId)) {
            return Optional.of("rp_id is not a valid WebAuthn RP ID");
        }
        if (origins == null || origins.isEmpty()) {
            return Optional.of("origins is empty");
        }
        for (String value : origins) {
            URI origin = absoluteOrigin(value);
            if (origin == null) {
                return Optional.of("origin is not an absolute HTTP(S) origin: " + value);
            }
            String host = origin.getHost().toLowerCase(Locale.ROOT);
            if (!host.equals(normalizedRpId) && !host.endsWith("." + normalizedRpId)) {
                return Optional.of("origin host is not covered by rp_id: " + value);
            }
        }
        return Optional.empty();
    }

    private static boolean isValidRpId(String value) {
        if (StringUtils.isBlank(value) || value.contains("/") || value.contains("@")
                || value.startsWith(".") || value.endsWith(".") || value.contains("..")
                || !HOST_PATTERN.matcher(value).matches()) {
            return false;
        }
        if ("localhost".equals(value) || value.contains(":") || value.matches("^[0-9.]+$")) {
            return true;
        }
        return value.length() <= 253 && labelsAreValid(value);
    }

    private static boolean labelsAreValid(String value) {
        for (String label : value.split("\\.", -1)) {
            if (label.isEmpty() || label.length() > 63
                    || !label.matches("^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$")) {
                return false;
            }
        }
        return true;
    }

    /**
     * 解析绝对 origin。
     *
     * @param value origin 字面量
     * @return origin；形状非法时为空
     */
    private static URI absoluteOrigin(String value) {
        if (StringUtils.isBlank(value) || !value.equals(value.trim())) {
            return null;
        }
        try {
            URI origin = URI.create(value);
            if (StringUtils.isBlank(origin.getHost())
                    || origin.getUserInfo() != null || StringUtils.isNotEmpty(origin.getRawPath())
                    || origin.getRawQuery() != null || origin.getRawFragment() != null
                    || origin.getPort() > 65535) {
                return null;
            }
            String scheme = origin.getScheme();
            return "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme) ? origin : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * Java 8 环境下的集合兼容工具。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class CollectionsCompat {
        private CollectionsCompat() {
        }

        private static <T> List<T> unmodifiableList(List<T> values) {
            return java.util.Collections.unmodifiableList(values);
        }
    }
}
