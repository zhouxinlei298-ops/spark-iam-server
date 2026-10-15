package org.apollo.oauth.iam.protocol.infrastructure.introspection;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.SameClientIntrospectionScopePolicy;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopePolicy;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * <p>
 * 宿主范围化内省策略：默认最严，按登记数据逐点放开。
 * </p>
 *
 * <p>判定顺序（每一层都 fail-closed）：</p>
 *
 * <ol>
 *   <li>调用方不在受信白名单 → 回落框架默认「同 client」；跨客户端一律拒绝，行为与现状一致；</li>
 *   <li>调用方与令牌同 client → 允许（本来就属于默认范围）；</li>
 *   <li>跨客户端自省单独限流，超限或限流组件不可用 → 拒绝；</li>
 *   <li>{@code iam.introspection.scope.client-allow-list} 非空 → 只认该集合（更紧）；</li>
 *   <li>否则按「同租户」判定，租户取自 {@link RegisteredClient#attributes()} 的 {@code tenant_id}；
 *       任一侧缺失或客户端未登记 → 拒绝。</li>
 * </ol>
 *
 * <p>判定结果只进入审计与日志：不允许与未知令牌在协议上不可区分（RFC 7662 §2.2）。
 * 本类不接收令牌原文，也不得把请求参数当作授权输入。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public class ApolloTenantIntrospectionScopePolicy implements TokenIntrospectionScopePolicy {

    private static final Logger log = LoggerFactory.getLogger(ApolloTenantIntrospectionScopePolicy.class);

    /**
     * 注册客户端属性中的租户键，与授权交互、准入策略使用同一来源。
     */
    private static final String TENANT_ID_ATTRIBUTE = "tenant_id";

    private final RegisteredClientRepository registeredClientRepository;
    private final ApolloIntrospectionScopeProperties properties;
    private final ApolloIntrospectionRateLimiter rateLimiter;
    private final ApolloIntrospectionAuditRecorder auditRecorder;

    /**
     * 创建宿主范围化内省策略
     *
     * @param registeredClientRepository 注册客户端仓库（租户来源）
     * @param properties                 内省范围配置
     * @param rateLimiter                跨客户端内省限流器
     * @param auditRecorder              范围判定审计记录器
     */
    public ApolloTenantIntrospectionScopePolicy(RegisteredClientRepository registeredClientRepository,
                                                ApolloIntrospectionScopeProperties properties,
                                                ApolloIntrospectionRateLimiter rateLimiter,
                                                ApolloIntrospectionAuditRecorder auditRecorder) {
        this.registeredClientRepository = registeredClientRepository;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.auditRecorder = auditRecorder;
    }

    @Override
    public boolean allows(String callerClientId, String tokenClientId) {
        try {
            return decide(callerClientId, tokenClientId);
        } catch (RuntimeException exception) {
            // 策略异常不允许升级成端点 500：按 RFC 7662 §2.2 收敛为 active=false
            log.error("Introspection scope policy failed (fail-closed): caller={}, target={}",
                    callerClientId, tokenClientId, exception);
            return false;
        }
    }

    private boolean decide(String callerClientId, String tokenClientId) {
        if (!isTrustedCaller(callerClientId)) {
            return SameClientIntrospectionScopePolicy.INSTANCE.allows(callerClientId, tokenClientId);
        }
        if (StringUtils.isBlank(callerClientId) || callerClientId.equals(tokenClientId)) {
            return true;
        }
        if (!rateLimiter.allow(callerClientId)) {
            auditRecorder.record(callerClientId, null, tokenClientId, null,
                    ApolloIntrospectionScopeOutcome.RATE_LIMITED);
            return false;
        }
        String callerTenantId = tenantIdOf(callerClientId);
        String tokenTenantId = tenantIdOf(tokenClientId);
        ApolloIntrospectionScopeOutcome outcome = resolveOutcome(callerTenantId, tokenTenantId, tokenClientId);
        auditRecorder.record(callerClientId, callerTenantId, tokenClientId, tokenTenantId, outcome);
        return outcome.allowed();
    }

    private ApolloIntrospectionScopeOutcome resolveOutcome(String callerTenantId, String tokenTenantId,
                                                           String tokenClientId) {
        List<String> clientAllowList = properties.getClientAllowList();
        if (clientAllowList != null && !clientAllowList.isEmpty()) {
            return clientAllowList.contains(tokenClientId)
                    ? ApolloIntrospectionScopeOutcome.CLIENT_ALLOW_LIST
                    : ApolloIntrospectionScopeOutcome.OUTSIDE_SCOPE;
        }
        if (StringUtils.isBlank(tokenTenantId) || StringUtils.isBlank(callerTenantId)) {
            return ApolloIntrospectionScopeOutcome.UNKNOWN_CLIENT;
        }
        return callerTenantId.equals(tokenTenantId)
                ? ApolloIntrospectionScopeOutcome.SAME_TENANT
                : ApolloIntrospectionScopeOutcome.TENANT_MISMATCH;
    }

    private boolean isTrustedCaller(String callerClientId) {
        List<String> trustedCallers = properties.getTrustedCallers();
        return StringUtils.isNotBlank(callerClientId)
                && trustedCallers != null && trustedCallers.contains(callerClientId);
    }

    private String tenantIdOf(String clientId) {
        if (StringUtils.isBlank(clientId)) {
            return null;
        }
        try {
            RegisteredClient client = registeredClientRepository.findByClientId(clientId);
            Object tenantId = client == null ? null : client.attributes().get(TENANT_ID_ATTRIBUTE);
            return tenantId == null ? null : String.valueOf(tenantId);
        } catch (RegisteredClientNotFoundException exception) {
            return null;
        }
    }
}
