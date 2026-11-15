package com.github.sparkzxl.oauth.administration.principal.application.port;

import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;

/**
 * 公开账号可信挑战验证端口；浏览器提供的结果必须经供应商服务端验证及一次性接收。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicAccountChallengeVerifier {
    /**
     * 是否已装配可用的真实供应商验证能力；默认关闭，不作为单次挑战证明。
     *
     * @return 能执行服务端验证时为真，仍须逐请求 verify
     */
    default boolean available() {
        return false;
    }

    /**
     * 签发绑定当前流程与动作的挑战；仅在 {@link #available()} 为真时调用。
     *
     * @param tenant  路径租户
     * @param purpose 注册或密码重置用途
     * @param flowId  权威流程 ID
     * @param action  后端固定动作，不能由 caller 选择
     * @return 挑战签发结果；不可用或签发失败时为空，调用方按无挑战处理
     */
    PublicAccountChallengeVO issue(String tenant, String purpose, String flowId, String action);

    /**
     * 校验受信挑战并接收其一次性证明；失败、超时、缺配置或重放均返回假。
     *
     * @param tenant        路径租户
     * @param purpose       注册或密码重置用途
     * @param flowId        权威流程 ID
     * @param action        后端固定动作，不能由 caller 选择
     * @param response      浏览器提交的不可信供应商响应，不记录日志
     * @param clientAddress 经可信代理解析后的来源
     * @return 已验证场景、时效、绑定并防重放的证明才为真
     */
    boolean verify(String tenant, String purpose, String flowId, String action, String response, String clientAddress);
}
