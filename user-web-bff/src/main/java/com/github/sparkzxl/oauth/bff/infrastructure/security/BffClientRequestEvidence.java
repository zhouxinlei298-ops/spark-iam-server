package com.github.sparkzxl.oauth.bff.infrastructure.security;

import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;

/**
 * 登录客户端证据采集工具
 *
 * <p>只在会话创建与存量会话补齐元数据时采集一次 IP / User-Agent。原始值仅落存储，
 * 任何对用户展示的出口都必须先经过 {@code BffClientDeviceInfo} 脱敏。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
public final class BffClientRequestEvidence {

    /**
     * User-Agent 超长截断上限：粗粒度识别只需要产品令牌，超长头部没有保留价值。
     */
    private static final int MAX_USER_AGENT_LENGTH = 256;

    private BffClientRequestEvidence() {
    }

    /**
     * 采集客户端 IP
     *
     * <p>优先取 {@code X-Forwarded-For} 第一跳（部署在反向代理之后时即为真实客户端），
     * 否则回退到直连远端地址。</p>
     *
     * @param request 当前登录回调请求
     * @return 客户端 IP；无法取得时返回 null
     */
    public static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.isNotBlank(forwardedFor)) {
            int separator = forwardedFor.indexOf(',');
            String firstHop = separator > 0 ? forwardedFor.substring(0, separator) : forwardedFor;
            return StringUtils.trimToNull(firstHop);
        }
        return StringUtils.trimToNull(request.getRemoteAddr());
    }

    /**
     * 采集原始 User-Agent
     *
     * @param request 当前登录回调请求
     * @return 截断到 256 字符的原始 User-Agent；未携带时返回 null
     */
    public static String userAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String userAgent = StringUtils.trimToNull(request.getHeader("User-Agent"));
        return userAgent == null || userAgent.length() <= MAX_USER_AGENT_LENGTH
                ? userAgent : userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }
}
