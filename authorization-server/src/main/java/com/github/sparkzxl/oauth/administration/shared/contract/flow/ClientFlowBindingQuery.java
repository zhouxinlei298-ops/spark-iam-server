package com.github.sparkzxl.oauth.administration.shared.contract.flow;

/**
 * Flow 选择同步读取；data owner: administration.oauth；consumer: IAM authorization。
 * <p>缺失返回 null，数据源异常直接传播。保持原查询过滤和租户拦截器边界，不增加缓存。
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface ClientFlowBindingQuery {

    /**
     * 查询客户端绑定的 Flow 选择。
     *
     * @param clientId 客户端 ID
     * @param flowType Flow 类型
     * @return Flow 选择快照；绑定不存在时返回 {@code null}
     */
    FlowSelectionSnapshot findClientBinding(String clientId, String flowType);
}
