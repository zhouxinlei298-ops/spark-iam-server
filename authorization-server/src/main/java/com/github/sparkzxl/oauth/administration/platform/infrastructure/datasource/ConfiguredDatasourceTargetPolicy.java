package com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.port.DatasourceTargetPolicy;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DatasourceSecurityProperties;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 配置驱动的数据源目标安全策略（A-04，2026-11-05；2026-12-03 反向移植 uc
 * 「信任集跟随主数据源」机制）。
 *
 * <p>规则（默认全部拒绝，fail-closed）：</p>
 * <ul>
 * <li>回环 / 链路本地（含 169.254.169.254 云元数据）/ 站点本地（私网）/ 通配 / 组播
 * 地址拒绝，除非命中信任地址；</li>
 * <li><b>信任地址 = 主数据源地址</b>（反向移植 uc 用户裁决：allowed 白名单不再作为手工
 * 登记项，跟随 {@code spring.datasource.url} 主库地址——动态数据源目标与主库保持同一
 * 数据库地址时自动放行，无需 Nacos 登记）；</li>
 * <li>{@code spark-iam.datasource.allowed-cidrs} 降级为可选补充网段（多库异址部署的
 * 逃生口，默认无需配置）；</li>
 * <li>公网地址放行（对接外部数据库的合法形态）；</li>
 * <li>host 无法解析一律拒绝（不抛 UnknownHostException 给连接池）；</li>
 * <li>{@code databaseName} 禁 {@code ? ; # / \\} 与控制字符——它们能改写 JDBC URL
 * 语义（追加参数或切换数据库）。</li>
 * </ul>
 *
 * <p>保存时与建池前调用同一套校验；建池前对最终 IP 二次解析比对，防 DNS rebinding。
 * 主数据源地址懒解析并缓存（含解析失败=空信任集的结果，避免反复 DNS）。
 * 异常契约按 iam 惯例：ResponseStatusException（HTTP 400），非 uc 的 ArgumentException。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Slf4j
@Component
public class ConfiguredDatasourceTargetPolicy implements DatasourceTargetPolicy {

    private static final String DATABASE_NAME_FORBIDDEN = "?;#/\\";
    private static final byte[] METADATA_IP_V4 = new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254};

    /**
     * 主数据源 JDBC URL 候选键（按序取第一个非空值）：
     * 经典单池键（dev/prod Nacos 物料实证键形）→ druid 显式键 → dynamic-datasource 主池键
     * （预留，键形变化时在此扩展）。
     */
    private static final String[] PRIMARY_URL_KEYS = {
            "spring.datasource.url",
            "spring.datasource.druid.url",
            "spring.datasource.dynamic.datasource.master.url"
    };

    private final DatasourceSecurityProperties properties;
    private final Environment environment;

    private volatile Set<InetAddress> primaryAddresses;

    /**
     * ConfiguredDatasourceTargetPolicy构造器。
     *
     * @param properties 数据源安全配置参数
     * @param environment 环境配置（读取主数据源 JDBC URL）
     */
    public ConfiguredDatasourceTargetPolicy(DatasourceSecurityProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void validateTarget(String host, String databaseName) {
        validateDatabaseName(databaseName);
        assertConnectable(host);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void assertConnectable(String host) {
        if (StringUtils.isBlank(host)) {
            throw reject("数据源主机不能为空");
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host.trim());
        } catch (UnknownHostException exception) {
            throw reject("数据源主机无法解析: " + host);
        }
        for (InetAddress address : addresses) {
            requireAllowed(address, host);
        }
    }

    private void requireAllowed(InetAddress address, String host) {
        if (isForbiddenAddress(address) && !isAllowed(address)) {
            throw reject("数据源地址不被允许（动态数据源目标须与主数据源同一数据库地址，"
                    + "异址网段需登记 spark-iam.datasource.allowed-cidrs）: " + host);
        }
    }

    private boolean isAllowed(InetAddress address) {
        if (isPrimaryDatasourceAddress(address)) {
            return true;
        }
        return isAllowedByCidr(address);
    }

    private boolean isForbiddenAddress(InetAddress address) {
        if (Arrays.equals(address.getAddress(), METADATA_IP_V4)) {
            return true;
        }
        return address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isAnyLocalAddress()
                || address.isMulticastAddress();
    }

    /**
     * 目标地址是否与主数据源地址一致（按解析后的 IP 字节比较，主库同址即信任）。
     */
    private boolean isPrimaryDatasourceAddress(InetAddress address) {
        byte[] target = address.getAddress();
        for (InetAddress primary : resolvePrimaryAddresses()) {
            if (Arrays.equals(primary.getAddress(), target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 懒解析主数据源地址并缓存（解析失败=空信任集，同样缓存避免反复 DNS）。
     */
    private Set<InetAddress> resolvePrimaryAddresses() {
        Set<InetAddress> cached = primaryAddresses;
        if (cached != null) {
            return cached;
        }
        Set<InetAddress> resolved = Collections.emptySet();
        String url = resolvePrimaryJdbcUrl();
        String host = url == null ? null : extractHostFromJdbcUrl(url);
        if (StringUtils.isNotBlank(host)) {
            try {
                resolved = new HashSet<>(Arrays.asList(InetAddress.getAllByName(host)));
                log.info("数据源 SSRF 信任地址跟随主数据源: {} -> {}", host, resolved);
            } catch (UnknownHostException exception) {
                log.warn("主数据源地址解析失败，SSRF 信任集为空（仅公网/allowed-cidrs 可用）: {}", host);
            }
        } else {
            log.info("未读取到主数据源 JDBC URL，SSRF 信任集为空（仅公网/allowed-cidrs 可用）");
        }
        primaryAddresses = resolved;
        return resolved;
    }

    private String resolvePrimaryJdbcUrl() {
        for (String key : PRIMARY_URL_KEYS) {
            String value = environment.getProperty(key);
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    /**
     * 从 JDBC URL 提取主机名（支持 //host:port/db 与 Oracle thin:@//host 形态；
     * 去掉端口/路径/参数段，粗粒度即可——完整语义校验由后续 DNS 解析承担）。
     */
    private String extractHostFromJdbcUrl(String url) {
        String authority;
        int schemeEnd = url.indexOf("://");
        if (schemeEnd >= 0) {
            authority = url.substring(schemeEnd + 3);
        } else {
            int at = url.indexOf("@//");
            if (at < 0) {
                return null;
            }
            authority = url.substring(at + 3);
        }
        int slash = authority.indexOf('/');
        if (slash >= 0) {
            authority = authority.substring(0, slash);
        }
        int semi = authority.indexOf(';');
        if (semi >= 0) {
            authority = authority.substring(0, semi);
        }
        int colon = authority.lastIndexOf(':');
        if (colon >= 0) {
            authority = authority.substring(0, colon);
        }
        return authority.trim();
    }

    private boolean isAllowedByCidr(InetAddress address) {
        List<String> cidrs = properties.getAllowedCidrs();
        if (cidrs == null || cidrs.isEmpty()) {
            return false;
        }
        byte[] target = address.getAddress();
        for (String cidr : cidrs) {
            if (matchesCidr(cidr, target)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesCidr(String cidr, byte[] target) {
        if (StringUtils.isBlank(cidr) || !cidr.contains("/")) {
            return false;
        }
        String[] parts = cidr.trim().split("/", 2);
        try {
            byte[] network = InetAddress.getByName(parts[0]).getAddress();
            int prefixBits = Integer.parseInt(parts[1]);
            if (network.length != target.length || prefixBits < 0 || prefixBits > network.length * 8) {
                return false;
            }
            return samePrefix(network, target, prefixBits);
        } catch (UnknownHostException | NumberFormatException exception) {
            // 配置错误的 CIDR 不放行也不阻断其他条目，交由告警暴露
            return false;
        }
    }

    private boolean samePrefix(byte[] network, byte[] target, int prefixBits) {
        int fullBytes = prefixBits / 8;
        int remainBits = prefixBits % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (network[i] != target[i]) {
                return false;
            }
        }
        if (remainBits == 0) {
            return true;
        }
        int mask = 0xFF00 >> remainBits;
        int last = fullBytes;
        return (network[last] & mask) == (target[last] & mask);
    }

    private void validateDatabaseName(String databaseName) {
        if (StringUtils.isBlank(databaseName)) {
            return;
        }
        for (char candidate : databaseName.toCharArray()) {
            if (DATABASE_NAME_FORBIDDEN.indexOf(candidate) >= 0 || candidate < 0x20 || candidate == 0x7F) {
                throw reject("数据库名包含非法字符: " + candidate);
            }
        }
    }

    private ResponseStatusException reject(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
