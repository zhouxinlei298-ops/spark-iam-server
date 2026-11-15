package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.net.URI;
import java.util.Arrays;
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

    private static String empty(String value) {
        return value == null ? "" : value;
    }
}
