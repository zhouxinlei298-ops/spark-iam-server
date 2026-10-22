package org.apollo.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.SameClientIntrospectionScopePolicy;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopeContext;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopePolicy;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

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
     * 应用绑定只读契约；用于"caller 命中 token 受众"判定，可为空（视为不命中）。
     */
    private final ApplicationProtocolProfileQuery applicationProtocolProfileQuery;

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
        this(registeredClientRepository, properties, rateLimiter, auditRecorder, null);
    }

    /**
     * 创建宿主范围化内省策略（含受众匹配判定所需的绑定读取）。
     *
     * @param registeredClientRepository     注册客户端仓库（租户来源）
     * @param properties                     内省范围配置
     * @param rateLimiter                    跨客户端内省限流器
     * @param auditRecorder                  范围判定审计记录器
     * @param applicationProtocolProfileQuery 应用绑定只读契约；为空时受众匹配规则不生效
     */
    public ApolloTenantIntrospectionScopePolicy(RegisteredClientRepository registeredClientRepository,
                                                ApolloIntrospectionScopeProperties properties,
                                                ApolloIntrospectionRateLimiter rateLimiter,
                                                ApolloIntrospectionAuditRecorder auditRecorder,
                                                org.apollo.oauth.administration.shared.contract.application
                                                        .ApplicationProtocolProfileQuery applicationProtocolProfileQuery) {
        this.registeredClientRepository = registeredClientRepository;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.auditRecorder = auditRecorder;
        this.applicationProtocolProfileQuery = applicationProtocolProfileQuery;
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

    /**
     * 基于完整授权上下文判定；在原有判定之后追加可选的"caller 命中 token 受众"依据。
     *
     * <p>顺序保持不变：白名单外回落默认同 client → 同 client 放行 → 限流 → allow-list（更紧）→
     * 同租户。仅当 allow-list 未命中且 {@code caller-audience-match} 开启时，才额外检查调用方是否
     * 绑定了该 token 的授权资源；命中即放行，仍写审计与计数。任何异常一律 fail-closed。</p>
     *
     * @param context 内省判定上下文（服务端事实）
     * @return 允许时返回 {@code true}
     */
    @Override
    public boolean allows(TokenIntrospectionScopeContext context) {
        if (context == null) {
            return false;
        }
        try {
            if (decide(context.callerClientId(), context.tokenClientId())) {
                return true;
            }
            if (!properties.isCallerAudienceMatch() || !isTrustedCaller(context.callerClientId())
                    || StringUtils.isBlank(context.callerClientId())
                    || context.callerClientId().equals(context.tokenClientId())
                    || StringUtils.isBlank(context.authorizedResource())) {
                return false;
            }
            List<String> clientAllowList = properties.getClientAllowList();
            if (clientAllowList != null && !clientAllowList.isEmpty()) {
                // 显式 allow-list 是更紧的分区：配了就只认该集合，受众匹配不得把它放宽。
                return false;
            }
            if (!audienceMatch(context)) {
                auditRecorder.record(context.callerClientId(),
                        tenantIdOf(context.callerClientId()), context.tokenClientId(),
                        tenantIdOf(context.tokenClientId()),
                        ApolloIntrospectionScopeOutcome.AUDIENCE_MISMATCH);
                return false;
            }
            auditRecorder.record(context.callerClientId(), tenantIdOf(context.callerClientId()),
                    context.tokenClientId(), tenantIdOf(context.tokenClientId()),
                    ApolloIntrospectionScopeOutcome.CALLER_AUDIENCE_MATCH);
            return true;
        } catch (RuntimeException exception) {
            log.error("Introspection scope policy failed (fail-closed): caller={}, target={}",
                    context.callerClientId(), context.tokenClientId(), exception);
            return false;
        }
    }

    /**
     * 判断调用方是否绑定了该 token 的授权资源。
     *
     * <p>两侧都来自登记数据：调用方 client id 由端点认证得出，token 受众来自授权账本；
     * 绑定集合复用运行期同一份 fail-closed 读取。读取异常或资源未登记一律视为不命中。</p>
     *
     * @param context 判定上下文
     * @return 命中时返回 {@code true}
     */
    private boolean audienceMatch(TokenIntrospectionScopeContext context) {
        if (applicationProtocolProfileQuery == null) {
            return false;
        }
        return applicationProtocolProfileQuery.findByAppId(context.callerClientId())
                .map(profile -> profile.getResources().stream()
                        .anyMatch(binding -> context.authorizedResource()
                                .equals(binding.getResourceIndicator())))
                .orElse(false);
    }

    private boolean decide(String callerClientId, String tokenClientId) {
        if (!isTrustedCaller(callerClientId)) {
            return SameClientIntrospectionScopePolicy.INSTANCE.allows(callerClientId, tokenClientId);
        }
        if (StringUtils.isBlank(callerClientId) || callerClientId.equals(tokenClientId)) {
            return true;
        }
        ApolloIntrospectionRateLimitDecision rateLimit = rateLimiter.check(callerClientId);
        if (!rateLimit.allowed()) {
            ApolloIntrospectionScopeOutcome outcome = rateLimit.unavailable()
                    ? ApolloIntrospectionScopeOutcome.RATE_LIMITER_UNAVAILABLE
                    : ApolloIntrospectionScopeOutcome.RATE_LIMITED;
            auditRecorder.record(callerClientId, null, tokenClientId, null, outcome);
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
