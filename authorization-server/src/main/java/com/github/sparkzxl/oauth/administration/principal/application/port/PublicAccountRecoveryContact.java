package com.github.sparkzxl.oauth.administration.principal.application.port;

import java.util.Optional;

/**
 * 按可信租户与内部主体读取已授权恢复邮箱；不得使用用户行投影或调用者地址回退。
 * 实现必须复用受控揭示与审计，故障或能力未就绪时返回空，明文仅用于当前请求内存。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicAccountRecoveryContact {
    /**
     * 已验证状态仍由业务用户快照复核，本端口只返回受控读取的明文渠道。
     *
     * @param tenant    已验证的租户标识
     * @param subjectId 同租户固定内部主体标识
     * @return 受控读取的明文恢复邮箱；未就绪、读取失败或未授权时返回空
     */
    Optional<String> verifiedEmail(String tenant, Long subjectId);
}
