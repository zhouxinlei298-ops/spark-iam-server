package com.github.sparkzxl.oauth.iam.shared.context;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextAttributes;
import com.github.sparkzxl.iam.core.context.OauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.context.TenantId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 的 OAuth 上下文绑定实现：向宿主 {@code RequestLocalContextHolder}、MDC 与框架
 * {@code OauthContextHolder} 同步写入，并在作用域关闭时整体还原。
 * </p>
 *
 * <p>本类承载的是<strong>安全上下文</strong>（身份/租户/来源，缺失必须 fail-closed）；
 * 框架另有面向"注册客户端解析复用"的执行域（{@code RegisteredClientExecutionScope} +
 * 装配期包装的仓储装饰器），二者不可合并。判定规则与四条硬约束见
 * {@code spark-iam/docs/18-oauth-context-binding.md} 18.4.1。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOauthContextBinder implements OauthContextBinder {

    /**
     * 请求租户属性键，取框架保留键 {@link OauthContextAttributes#TENANT_ID}；
     * 保留旧常量名以避免散落的调用点改名。
     */
    public static final String TENANT_ID_KEY = OauthContextAttributes.TENANT_ID;

    /**
     * {@inheritDoc}
     */
    @Override
    public OauthContextScope bind(OauthContext context) {
        String tenantId = context.attribute(TENANT_ID_KEY);
        validateTenantId(context, tenantId);

        Optional<OauthContext> existing = OauthContextHolder.current();
        if (existing.isPresent()) {
            if (existing.get().hasSameAttribute(TENANT_ID_KEY, context)) {
                return OauthContextScope.NO_OP;
            }
            throw new IllegalStateException(
                    "Cannot replace a trusted tenant context inside an active operation");
        }

        Map<String, Object> savedMap = RequestLocalContextHolder.getLocalMap() == null
                ? Collections.emptyMap()
                : new LinkedHashMap<>(RequestLocalContextHolder.getLocalMap());

        RequestLocalContextHolder.setLocalMap(new LinkedHashMap<>(savedMap));

        if (StringUtils.isNotBlank(tenantId)) {
            RequestLocalContextHolder.setTenantId(tenantId);
        }

        String previousMdcTenantId = MDC.get(BaseContextConstants.TENANT_ID);
        if (StringUtils.isNotBlank(tenantId)) {
            MDC.put(BaseContextConstants.TENANT_ID, tenantId);
        }

        for (Map.Entry<String, Object> entry : context.attributes().entrySet()) {
            if (!TENANT_ID_KEY.equals(entry.getKey())) {
                RequestLocalContextHolder.set(entry.getKey(), entry.getValue());
            }
        }

        OauthContext previous = OauthContextHolder.bindDirect(context);

        return () -> {
            RequestLocalContextHolder.setLocalMap(savedMap);
            if (previousMdcTenantId == null) {
                MDC.remove(BaseContextConstants.TENANT_ID);
            } else {
                MDC.put(BaseContextConstants.TENANT_ID, previousMdcTenantId);
            }
            OauthContextHolder.restore(previous);
        };
    }

    private void validateTenantId(OauthContext context, String tenantId) {
        TenantId typedTenantId = context.tenantId();
        if (typedTenantId == null || StringUtils.isBlank(tenantId)) {
            throw new IllegalStateException("Apollo OAuth context requires a typed tenantId");
        }
        if (typedTenantId != null && !typedTenantId.value().equals(tenantId)) {
            throw new IllegalStateException("Typed tenantId conflicts with the reserved tenant attribute");
        }
    }
}
