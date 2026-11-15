package com.github.sparkzxl.oauth.administration.principal.application.port;

import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;

/**
 * 已验证密码重置的同库提交端口。调用前必须校验浏览器、固定完整请求、主体及可信恢复渠道。
 * 返回 PASSWORD_RESET 仅表示改密与撤销意图已提交，不代表旧凭据已撤销或可以登录。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
public interface PublicPasswordResetCommit {
    /**
     * 固定租户由 command 提供；主体、启动版本及持久化邮箱值必须来自同一可信快照，禁止已有事务调用。
     *
     * @param command         已获流程授权且固定请求比较材料的操作绑定
     * @param subjectId       同租户固定内部主体标识
     * @param expectedVersion 流程启动时固定的用户版本
     * @param expectedEmail   用户行持久化渠道快照，不是明文投递地址
     * @param encodedPassword 已编码的新密码，禁止传入明文
     * @return 密码及撤销意图已提交的最小结果，不表示旧凭据已失效或可以登录
     */
    PublicAccountOperationResult commit(PublicAccountOperationCommand command, Long subjectId,
                                       int expectedVersion, String expectedEmail, String encodedPassword);
}
