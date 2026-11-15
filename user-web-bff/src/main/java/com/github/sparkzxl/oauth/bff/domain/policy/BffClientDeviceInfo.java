package com.github.sparkzxl.oauth.bff.domain.policy;

import org.apache.commons.lang3.StringUtils;

/**
 * 登录客户端信息脱敏策略
 *
 * <p>会话中保存的原始 IP 与 User-Agent 只用于服务端安全分析，绝不允许原样离开存储。
 * 会话管理视图只允许输出本类产出的脱敏 IP 与粗粒度浏览器/操作系统事实，
 * 即使页面截图泄露也不会暴露用户设备的精确指纹。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
public final class BffClientDeviceInfo {

    private BffClientDeviceInfo() {
    }

    /**
     * 展示用 IP 脱敏
     *
     * <p>IPv4 保留前两段，IPv6 保留前两组，其余以 * 掩盖。</p>
     *
     * @param ip 登录时采集的原始 IP
     * @return 脱敏后的 IP；入参为空白或格式无法解析时返回 null，由调用方渲染占位文案
     */
    public static String maskedIp(String ip) {
        String value = StringUtils.defaultIfBlank(ip, null);
        if (value == null) {
            return null;
        }
        if (value.contains(":")) {
            String[] groups = value.split(":");
            if (groups.length < 2 || StringUtils.isBlank(groups[0]) || StringUtils.isBlank(groups[1])) {
                return null;
            }
            return groups[0] + ":" + groups[1] + ":*";
        }
        String[] octets = value.split("\\.");
        if (octets.length != 4) {
            return null;
        }
        return octets[0] + "." + octets[1] + ".*.*";
    }

    /**
     * 识别浏览器家族
     *
     * <p>只回传有限的浏览器家族名（如 Chrome / Edge），不回传版本号，
     * 保证同屏展示无法拼出完整 UA。</p>
     *
     * @param userAgent 登录时采集的原始 User-Agent
     * @return 浏览器家族名；无法识别时返回 null
     */
    public static String browserName(String userAgent) {
        String ua = defaultIfBlank(userAgent);
        if (ua == null) {
            return null;
        }
        if (ua.contains("Edg/")) {
            return "Edge";
        }
        if (ua.contains("OPR/") || ua.contains("Opera")) {
            return "Opera";
        }
        if (ua.contains("Firefox/")) {
            return "Firefox";
        }
        if (ua.contains("Chrome/") || ua.contains("Chromium")) {
            return "Chrome";
        }
        if (ua.contains("Safari/")) {
            return "Safari";
        }
        return null;
    }

    /**
     * 识别操作系统家族
     *
     * @param userAgent 登录时采集的原始 User-Agent
     * @return 操作系统家族名（如 macOS / Windows）；无法识别时返回 null
     */
    public static String operatingSystem(String userAgent) {
        String ua = defaultIfBlank(userAgent);
        if (ua == null) {
            return null;
        }
        if (ua.contains("Windows")) {
            return "Windows";
        }
        if (ua.contains("iPhone") || ua.contains("iPad")) {
            return "iOS";
        }
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) {
            return "macOS";
        }
        if (ua.contains("Android")) {
            return "Android";
        }
        if (ua.contains("CrOS")) {
            return "ChromeOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return null;
    }

    /**
     * 粗粒度设备形态判断
     *
     * @param userAgent 登录时采集的原始 User-Agent
     * @return 移动端返回 TRUE，桌面端返回 FALSE，无法判断时返回 null
     */
    public static Boolean mobileDevice(String userAgent) {
        String ua = defaultIfBlank(userAgent);
        if (ua == null) {
            return null;
        }
        if (ua.contains("Mobile") || ua.contains("iPhone") || ua.contains("iPad") || ua.contains("Android")) {
            return Boolean.TRUE;
        }
        return Boolean.FALSE;
    }

    private static String defaultIfBlank(String value) {
        return StringUtils.defaultIfBlank(value, null);
    }
}
