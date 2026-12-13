package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * 固定标识、用途及已引用位置保护；PUBLIC_ASSET不改变桶权限。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssStoragePolicy {

    private OssStoragePolicy() {
    }

    /**
     * 校验存储定义的用途、供应商参数与保护边界。
     *
     * @param value 待校验的存储配置定义
     */
    public static void validate(OssStorageDefinition value) {
        if (value.getClientId() == null
                || !value.getClientId().matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) {
            throw new IllegalArgumentException("clientId非法");
        }
        if (value.getName() == null
                || value.getName().trim().isEmpty()
                || value.getName().length() > 128) {
            throw new IllegalArgumentException("配置名称非法");
        }
        OssPurposeEnum.fromCode(value.getPurpose());
        if (value.getClientType() == null
                || value.getClientType().trim().isEmpty()
                || value.getClientType().length() > 64) {
            throw new IllegalArgumentException("存储类型非法");
        }
        http(value.getEndpoint());
        if (value.getDomain() != null && !value.getDomain().isEmpty()) {
            http(value.getDomain());
        }
        String bucket = value.getBucketName(), prefix = value.getObjectPrefix();
        if (bucket == null
                || bucket.length() < 3
                || bucket.length() > 63
                || !bucket.matches("[a-z0-9][a-z0-9.-]*[a-z0-9]")
                || bucket.contains("..")) {
            throw new IllegalArgumentException("Bucket非法");
        }
        if (prefix == null
                || prefix.length() > 512
                || (!prefix.isEmpty()
                && (!prefix.endsWith("/")
                || prefix.startsWith("/")
                || prefix.contains("\\")
                || prefix.contains("//")
                || Arrays.asList(prefix.split("/")).contains("..")
                || Arrays.asList(prefix.split("/")).contains(".")))) {
            throw new IllegalArgumentException("对象前缀非法");
        }
        if (value.getRegion() != null && value.getRegion().length() > 64) {
            throw new IllegalArgumentException("区域非法");
        }
        OssUploadTransferEnum.fromCode(value.getUploadTransfer());
    }

    /**
     * 拒绝修改已被引用配置的不可变存储位置。
     *
     * @param old        已锁定的当前配置定义
     * @param next       申请保存的新配置定义
     * @param referenced 当前配置是否已被历史附件或发布任务引用
     */
    public static void assertUpdate(
            OssStorageDefinition old, OssStorageDefinition next, boolean referenced) {
        if (!Objects.equals(old.getClientId(), next.getClientId())
                || !Objects.equals(old.getPurpose(), next.getPurpose())) {
            throw new IllegalArgumentException("clientId和用途不可修改");
        }
        if (referenced && locationChanged(old, next)) {
            throw new IllegalArgumentException("已引用配置的存储位置不可修改");
        }
    }

    /**
     * 比较影响历史文件定位的配置字段。
     *
     * @param a 变更前的配置定义
     * @param b 变更后的配置定义
     * @return 不可变存储位置字段发生变化时返回true
     */
    public static boolean locationChanged(OssStorageDefinition a, OssStorageDefinition b) {
        return !Objects.equals(a.getClientType(), b.getClientType())
                || !Objects.equals(a.getEndpoint(), b.getEndpoint())
                || !Objects.equals(empty(a.getRegion()), empty(b.getRegion()))
                || !Objects.equals(a.getBucketName(), b.getBucketName())
                || !Objects.equals(a.getObjectPrefix(), b.getObjectPrefix());
    }

    private static void http(String text) {
        try {
            URI uri = URI.create(text);
            if (text.length() > 512
                    || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null
                    || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("存储地址非法");
        }
    }

    /**
     * 解析存储配置的上传传输方式。
     *
     * <p>显式 relay/direct 为运维知情决策，直接生效；auto（含空白）按 Endpoint
     * host 内网特征判定：RFC1918 私有地址、loopback、link-local、IPv6 回环或
     * 内网域名后缀判定为服务端中转，其余（公网域名/公网 IP）判定为浏览器直传。
     * Endpoint 无法解析时按内网处理（中转是安全方向的失败关闭）。</p>
     *
     * @param uploadTransfer 配置声明的传输方式编码；空白视为 auto
     * @param endpoint 存储配置的供应商服务地址
     * @return 生效的上传传输方式
     * @author zhouxinlei
     * @since 2026-12-12
     */
    public static OssUploadTransferEnum resolveUploadTransfer(
            String uploadTransfer, String endpoint) {
        OssUploadTransferEnum configured = OssUploadTransferEnum.fromCode(uploadTransfer);
        if (configured != OssUploadTransferEnum.AUTO) {
            return configured;
        }
        return isPrivateEndpoint(endpoint)
                ? OssUploadTransferEnum.RELAY
                : OssUploadTransferEnum.DIRECT;
    }

    /**
     * 判断 Endpoint host 是否具备内网特征。
     *
     * @param endpoint 存储配置的供应商服务地址
     * @return 内网特征命中或无法解析返回 true
     */
    private static boolean isPrivateEndpoint(String endpoint) {
        if (endpoint == null || endpoint.trim().isEmpty()) {
            return true;
        }
        String host;
        try {
            host = URI.create(endpoint.trim()).getHost();
        } catch (RuntimeException invalidUri) {
            return true;
        }
        if (host == null || host.isEmpty()) {
            return true;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        // Java 8 URI.getHost 对 IPv6 保留方括号，统一剥除后比较。
        if (lower.startsWith("[") && lower.endsWith("]")) {
            lower = lower.substring(1, lower.length() - 1);
        }
        if ("localhost".equals(lower) || lower.endsWith(".localhost")) {
            return true;
        }
        if (lower.endsWith(".svc.cluster.local")
                || lower.endsWith(".internal")
                || lower.endsWith(".local")) {
            return true;
        }
        if (lower.startsWith("10.")
                || lower.startsWith("192.168.")
                || lower.startsWith("169.254.")
                || lower.startsWith("127.")) {
            return true;
        }
        if ("::1".equals(lower) || "0:0:0:0:0:0:0:1".equals(lower)) {
            return true;
        }
        // IPv6 私网与链路本地：fc00::/7（含 fd00::/8 唯一本地）与 fe80::/10 均不可直连。
        if (lower.indexOf(':') >= 0
                && (lower.startsWith("fc")
                        || lower.startsWith("fd")
                        || lower.startsWith("fe8")
                        || lower.startsWith("fe9")
                        || lower.startsWith("fea")
                        || lower.startsWith("feb"))) {
            return true;
        }
        if (lower.startsWith("172.")) {
            int second = secondOctet(lower);
            return second >= 16 && second <= 31;
        }
        return false;
    }

    /**
     * 解析点分 IPv4 地址的第二段数值，非法时返回 -1。
     *
     * @param host 小写 host
     * @return 第二段数值
     */
    private static int secondOctet(String host) {
        String[] segments = host.split("\\.");
        if (segments.length < 2) {
            return -1;
        }
        try {
            return Integer.parseInt(segments[1]);
        } catch (NumberFormatException invalidOctet) {
            return -1;
        }
    }

    private static String empty(String value) {
        return value == null ? "" : value;
    }
}
