package org.apollo.oauth.administration.shared.contract.flow;

/**
 * Flow 选择同步读取；data owner: administration.authentication；consumer: IAM authorization。
 * <p>缺失返回 null，数据源异常直接传播。保持原查询过滤和租户拦截器边界，不增加缓存。
 */
public interface TenantFlowSelectionQuery {
    FlowSelectionSnapshot findTenantSelection(String tenantId, String flowType);
}
