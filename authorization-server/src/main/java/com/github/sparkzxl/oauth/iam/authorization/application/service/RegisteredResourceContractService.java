package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolPlaneAudiencePolicyReader;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractEntry;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 客户端资源契约分发服务（049 号计划增量 1）。
 * </p>
 *
 * <p>契约与运行期准入出自同一 fail-closed 读取（{@link RegisteredResourceContractQuery}）：
 * 应用未登记、profile 停用或配置非法时返回 {@code null}，由接口层按协议失败渲染链拒绝，
 * 不做部分下发。{@code contract_version} 是绑定集合 + 版本 + 受众策略的确定性哈希（SHA-256），
 * 兼作 ETag；未变更时客户端刷新零成本。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RegisteredResourceContractService {

    private final RegisteredResourceContractQuery contractQuery;
    private final ProtocolPlaneAudiencePolicyReader audiencePolicyReader;

    /**
     * 创建契约分发服务。
     *
     * @param contractQuery        资源契约只读查询
     * @param audiencePolicyReader 部署级受众策略读取端口
     */
    public RegisteredResourceContractService(RegisteredResourceContractQuery contractQuery,
                                             ProtocolPlaneAudiencePolicyReader audiencePolicyReader) {
        this.contractQuery = contractQuery;
        this.audiencePolicyReader = audiencePolicyReader;
    }

    /**
     * 组装客户端自身契约（snake_case 协议体）。
     *
     * @param clientId 客户端标识（与应用 appId 同值）
     * @return 协议响应体；应用未登记、停用或配置非法时为 {@code null}（fail-closed）
     */
    public Map<String, Object> contract(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        Optional<RegisteredResourceContractSnapshot> snapshot = contractQuery.findContractByAppId(clientId);
        return snapshot.map(this::toBody).orElse(null);
    }

    private Map<String, Object> toBody(RegisteredResourceContractSnapshot snapshot) {
        String audiencePolicy = audiencePolicyReader.audiencePolicyValue();
        List<Map<String, Object>> resources = new ArrayList<>();
        List<RegisteredResourceContractEntry> sorted = new ArrayList<>(snapshot.getResources());
        sorted.sort(Comparator.comparing(RegisteredResourceContractEntry::getResourceIndicator));
        for (RegisteredResourceContractEntry entry : sorted) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("resource", entry.getResourceIndicator());
            item.put("audience", entry.getAudience());
            item.put("display_name", entry.getDisplayName());
            resources.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_id", snapshot.getAppId());
        body.put("audience_policy", audiencePolicy);
        body.put("resources", resources);
        body.put("contract_version", contractVersion(audiencePolicy, sorted));
        return body;
    }

    /**
     * 计算契约版本：受众策略 + 按资源 URI 排序的绑定集合 + 绑定版本与 profile 版本的
     * SHA-256 十六进制摘要；输入相同则输出恒定，兼作 ETag。
     *
     * @param audiencePolicy 受众策略 wire 值
     * @param resources      已按资源 URI 排序的契约条目
     * @return 64 位十六进制摘要
     */
    private static String contractVersion(String audiencePolicy, List<RegisteredResourceContractEntry> resources) {
        StringBuilder canonical = new StringBuilder(audiencePolicy);
        for (RegisteredResourceContractEntry entry : resources) {
            canonical.append('|').append(entry.getResourceIndicator())
                    .append('|').append(entry.getAudience())
                    .append('|').append(entry.getVersion());
        }
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
        byte[] hashed = digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(hashed.length * 2);
        for (byte value : hashed) {
            String digits = Integer.toHexString(value & 0xff);
            if (digits.length() == 1) {
                hex.append('0');
            }
            hex.append(digits);
        }
        return hex.toString();
    }
}
