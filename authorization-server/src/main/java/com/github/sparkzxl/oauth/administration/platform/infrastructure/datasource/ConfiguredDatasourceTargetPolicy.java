package com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.port.DatasourceTargetPolicy;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DatasourceSecurityProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 配置驱动的数据源目标安全策略（A-04，2026-11-05）。
 *
 * <p>规则（默认全部拒绝，fail-closed）：</p>
 * <ul>
 * <li>回环 / 链路本地（含 169.254.169.254 云元数据）/ 站点本地（私网）/ 通配 / 组播
 * 地址拒绝，除非命中 {@code spark-iam.datasource.allowed-cidrs} 登记网段；</li>
 * <li>公网地址放行（对接外部数据库的合法形态）；</li>
 * <li>host 无法解析一律拒绝（不抛 UnknownHostException 给连接池）；</li>
 * <li>{@code databaseName} 禁 {@code ? ; # / \\} 与控制字符——它们能改写 JDBC URL
 * 语义（追加参数或切换数据库）。</li>
 * </ul>
 *
 * <p>保存时与建池前调用同一套校验；建池前对最终 IP 二次解析比对，防 DNS rebinding。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Component
public class ConfiguredDatasourceTargetPolicy implements DatasourceTargetPolicy {

    private static final String DATABASE_NAME_FORBIDDEN = "?;#/\\";
    private static final byte[] METADATA_IP_V4 = new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254};

    private final DatasourceSecurityProperties properties;

    /**
     * ConfiguredDatasourceTargetPolicy构造器。
     *
     * @param properties 数据源安全配置参数
     */
    public ConfiguredDatasourceTargetPolicy(DatasourceSecurityProperties properties) {
        this.properties = properties;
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
        if (isForbiddenAddress(address) && !isAllowedByCidr(address)) {
            throw reject("数据源地址不被允许（私网/回环/元数据地址需登记业务网段）: " + host);
        }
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
