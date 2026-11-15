package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionFieldContributor;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;
import org.apache.commons.lang3.StringUtils;

/**
 * <p>
 * 宿主内省扩展字段贡献实现：给受信调用方补上做准入绑定所必需的两项事实——
 * 令牌所属客户端租户（{@code tenant_id}）与该令牌被授权使用的资源（{@code aud}）。
 * </p>
 *
 * <p>两项都来自服务端已有的事实，不做推断：</p>
 *
 * <ul>
 *   <li>{@code tenant_id}：注册客户端 {@code attributes} 的 {@code tenant_id}，与租户隔离、
 *       范围策略同源；客户端未登记时**不**输出该字段（不猜测、不回落默认租户）；</li>
 *   <li>{@code aud}：授权聚合里持久化的 RFC 8707 授权资源
 *       （{@link AuthorizationStorageProjection#AUTHORIZED_RESOURCE}）。若本次授权没有携带
 *       {@code resource}，则该令牌没有受众事实可报告，不输出字段——调用方据此 fail-closed，
 *       而不是由授权服务器替它猜一个受众。</li>
 * </ul>
 *
 * <p>只对 {@code 协议档案 introspection_caller_trusted} 内的调用方附加字段：字段是给受信
 * 资源服务器做绑定用的，不应无条件广播给所有能自省自己令牌的客户端。字段名必须已在宿主
 * {@code IamResponsePolicies} 的内省活跃扩展注册表中登记，否则渲染层按契约拒绝。</p>
 *
 * <p>令牌原文不进入本类：入参只有授权聚合与调用方身份。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public class ApolloIntrospectionFieldContributor implements TokenIntrospectionFieldContributor {

    /**
     * 令牌所属客户端租户的响应字段名；同时用于宿主扩展注册表登记。
     */
    public static final String TENANT_ID_FIELD = "tenant_id";

    /**
     * 令牌受众（RFC 8707 授权资源）的响应字段名；同时用于宿主扩展注册表登记。
     */
    public static final String AUDIENCE_FIELD = "aud";

    private static final String TENANT_ID_ATTRIBUTE = "tenant_id";

    private final RegisteredClientRepository registeredClientRepository;
    private final ApolloIntrospectionScopeProperties properties;
    private final ApplicationProtocolProfileQuery profileQuery;

    /**
     * 创建内省扩展字段贡献实现
     *
     * @param registeredClientRepository 注册客户端仓库（租户来源）
     * @param properties                 内省范围配置（提供受信调用方登记标志）
     */
    public ApolloIntrospectionFieldContributor(RegisteredClientRepository registeredClientRepository,
                                               ApolloIntrospectionScopeProperties properties,
                                               ApplicationProtocolProfileQuery profileQuery) {
        this.registeredClientRepository = registeredClientRepository;
        this.properties = properties;
        this.profileQuery = profileQuery;
    }

    @Override
    public Map<String, Object> contribute(String callerClientId, Authorization authorization) {
        if (authorization == null || !isTrustedCaller(callerClientId)) {
            return Collections.emptyMap();
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        String tenantId = tenantIdOf(authorization.registeredClientId());
        if (StringUtils.isNotBlank(tenantId)) {
            fields.put(TENANT_ID_FIELD, tenantId);
        }
        String audience = authorizedResource(authorization);
        if (StringUtils.isNotBlank(audience)) {
            fields.put(AUDIENCE_FIELD, audience);
        }
        return fields;
    }

    private boolean isTrustedCaller(String callerClientId) {
        return StringUtils.isNotBlank(callerClientId) && profileQuery != null
                && profileQuery.findByAppId(callerClientId)
                .map(com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot::isIntrospectionCallerTrusted)
                .orElse(false);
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
            // 客户端已删除：没有租户事实可报告，省略字段而不是伪造默认租户
            return null;
        }
    }

    private String authorizedResource(Authorization authorization) {
        Map<String, Object> attributes = authorization.attributes();
        if (attributes == null) {
            return null;
        }
        Object resource = attributes.get(AuthorizationStorageProjection.AUTHORIZED_RESOURCE);
        return resource instanceof String ? (String) resource : null;
    }
}
