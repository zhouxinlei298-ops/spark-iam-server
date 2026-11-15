package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountClientAddressProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 公共账号流程客户端地址解析器
 * </p>
 * <p>
 * 默认使用容器远端地址；仅在直接 peer 属于显式登记代理网络时，从右向左解析有界转发链。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Component
public class PublicAccountClientAddressResolver {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");
    private static final Pattern IPV6_PATTERN = Pattern.compile(
            "^(([0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}"
                    + "|([0-9A-Fa-f]{1,4}:){1,7}:"
                    + "|([0-9A-Fa-f]{1,4}:){1,6}:[0-9A-Fa-f]{1,4}"
                    + "|([0-9A-Fa-f]{1,4}:){1,5}(:[0-9A-Fa-f]{1,4}){1,2}"
                    + "|([0-9A-Fa-f]{1,4}:){1,4}(:[0-9A-Fa-f]{1,4}){1,3}"
                    + "|([0-9A-Fa-f]{1,4}:){1,3}(:[0-9A-Fa-f]{1,4}){1,4}"
                    + "|([0-9A-Fa-f]{1,4}:){1,2}(:[0-9A-Fa-f]{1,4}){1,5}"
                    + "|[0-9A-Fa-f]{1,4}:((:[0-9A-Fa-f]{1,4}){1,6})"
                    + "|:((:[0-9A-Fa-f]{1,4}){1,7}|:)"
                    + "|::(ffff(:0{1,4})?:)?((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)"
                    + "|([0-9A-Fa-f]{1,4}:){1,4}:((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d))$");

    private final PublicAccountClientAddressProperties properties;

    /**
     * 创建公共账号流程客户端地址解析器
     *
     * @param properties 客户端地址配置
     */
    public PublicAccountClientAddressResolver(PublicAccountClientAddressProperties properties) {
        this.properties = properties;
    }

    /**
     * 解析限流使用的客户端地址
     *
     * @param request HTTP 请求
     * @return 可信客户端地址；未配置代理时返回容器远端地址
     */
    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        if (properties == null || !properties.isEnabled() || StringUtils.isBlank(properties.getHeaderName())) {
            return StringUtils.defaultString(request.getRemoteAddr());
        }
        String peer = StringUtils.defaultString(request.getRemoteAddr());
        if (!trusted(peer)) {
            return peer;
        }
        java.util.Enumeration<String> values = request.getHeaders(properties.getHeaderName());
        if (values == null || !values.hasMoreElements()) {
            return peer;
        }
        String value = values.nextElement();
        if (values.hasMoreElements() || value == null || value.length() > 2048) {
            return peer;
        }
        String[] chain = value.split(",", -1);
        if (chain.length > 16) {
            return peer;
        }
        // 从直接 peer 向左剥离已登记代理，不能信任客户端任意添加的最左 IP。
        String client = peer;
        for (int index = chain.length - 1; index >= 0; index--) {
            if (!trusted(client)) {
                break;
            }
            String candidate = forwardedFor(chain[index]);
            if (!validIp(candidate)) {
                return peer;
            }
            client = candidate;
        }
        return client;
    }

    /**
     * 匹配显式登记的代理网络；无效配置失败关闭，不做 DNS 查询。
     *
     * @param address 已校验或容器提供的 IP
     * @return 地址属于受信网络时为真
     */
    private boolean trusted(String address) {
        if (!validIp(address) || properties.getTrustedProxyCidrs() == null) {
            return false;
        }
        for (String cidr : properties.getTrustedProxyCidrs()) {
            try {
                if (cidr == null || !validIp(cidr.split("/", -1)[0])) {
                    return false;
                }
                if (new org.springframework.security.web.util.matcher.IpAddressMatcher(cidr).matches(address)) {
                    return true;
                }
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }
        return false;
    }

    /**
     * 解析转发 Header 中的第一个地址
     *
     * @param value Header 值
     * @return 去除端口和协议后的地址
     */
    private static String forwardedFor(String value) {
        if (StringUtils.isBlank(value)) {
            return "";
        }
        String candidate = value.split(",", 2)[0].trim();
        String lowerCase = candidate.toLowerCase();
        if (lowerCase.startsWith("for=")) {
            candidate = candidate.substring(4).trim();
        }
        if (candidate.startsWith("[") && candidate.contains("]")) {
            return candidate.substring(1, candidate.indexOf(']'));
        }
        if (candidate.startsWith("\"") && candidate.endsWith("\"") && candidate.length() > 1) {
            candidate = candidate.substring(1, candidate.length() - 1);
        }
        if (candidate.matches("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}"
                + "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d):\\d+$")) {
            candidate = candidate.substring(0, candidate.lastIndexOf(':'));
        }
        return candidate;
    }

    /**
     * 判断值是否为 IPv4 或 IPv6 地址
     *
     * @param value 候选值
     * @return 是 IP 地址时返回 {@code true}
     */
    private static boolean validIp(String value) {
        return StringUtils.isNotBlank(value)
                && (IPV4_PATTERN.matcher(value).matches()
                || (value.indexOf(':') >= 0 && IPV6_PATTERN.matcher(value).matches()));
    }
}
