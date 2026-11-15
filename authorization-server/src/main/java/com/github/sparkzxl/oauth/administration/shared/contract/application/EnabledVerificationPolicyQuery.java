package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.List;

/**
 * <p>
 * 按租户查询全部启用附加验证策略的宿主 Port。
 * </p>
 *
 * <p>与 {@link ApplicationVerificationPolicyQuery} 分开：后者是"按应用取策略"的单方法端口（宿主以 lambda 实现），
 * 需要保留其函数式语义；本端口只服务"当前租户是否启用某种附加验证方式"这类租户级判定，
 * 调用方不得据此推断具体应用的策略。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
public interface EnabledVerificationPolicyQuery {

    /**
     * 查询租户内全部启用策略。
     *
     * @param tenantId 租户 ID
     * @return 启用的策略快照列表；租户为空或无策略时返回空列表
     */
    List<ApplicationVerificationPolicySnapshot> findEnabled(String tenantId);
}
