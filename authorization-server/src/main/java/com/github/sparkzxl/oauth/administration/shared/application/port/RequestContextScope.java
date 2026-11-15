package com.github.sparkzxl.oauth.administration.shared.application.port;

import java.util.function.Supplier;

/**
 * <p>
 * 请求上下文写入端口
 * </p>
 * <p>
 * 需要临时切换租户或标记系统操作者的应用服务通过本端口执行，不再直接改写线程上下文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface RequestContextScope {

    /**
     * 把当前请求的租户绑定为目标租户，供本次请求后续读取使用；不恢复原上下文。
     *
     * <p>用于匿名/公开入口在进入下游用例前确定租户边界（例如公开注册完成流程）。</p>
     *
     * @param tenantId 目标租户
     */
    void bindTenant(String tenantId);

    /**
     * 在目标租户上下文中执行动作，执行结束后恢复进入前的上下文。
     *
     * @param tenantId 目标租户
     * @param action   待执行动作
     * @param <T>      返回类型
     * @return 动作返回值
     */
    <T> T runAsTenant(String tenantId, Supplier<T> action);

    /**
     * 把当前操作者标记为系统操作者（无自然人主体），供绑定、补偿等系统发起动作写入审计。
     *
     * <p>与 {@link #bindTenant(String)} 一样不恢复原上下文，生命周期由调用方所在请求决定。</p>
     */
    void markAsSystemActor();
}
