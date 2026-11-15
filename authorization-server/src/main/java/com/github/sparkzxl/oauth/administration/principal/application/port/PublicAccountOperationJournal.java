package com.github.sparkzxl.oauth.administration.principal.application.port;

import java.util.Optional;
import java.util.function.LongFunction;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;

/**
 * 公开账号同库操作记录边界；调用前必须取得可信流程授权并固定请求比较材料。
 * 不以本端口替代 Cookie、CSRF、票据或验证码检查。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicAccountOperationJournal {
    /**
     * 在操作行锁与同一事务内执行一次业务变更并写结果；同绑定重试仅返回已提交结果。
     * 回调只能同步写同库事务资源，不能在异步线程或事务外使用 executionVersion。
     * 不允许从已有业务事务中调用，以免预留提交和业务提交交错。
     *
     * @param command  已获流程授权且固定请求比较材料的操作绑定
     * @param mutation 行锁事务内同步执行的同库业务回调
     * @return 已提交的最小结果；同绑定重试返回原结果，事务失败时抛异常
     */
    PublicAccountOperationResult execute(PublicAccountOperationCommand command,
            LongFunction<PublicAccountOperationResult> mutation);

    /**
     * 完成结果的只读恢复；调用方必须先校验浏览器与流程，不产生账号或投递副作用。
     *
     * @param tenant  已验证的租户标识
     * @param purpose 固定入口用途
     * @param flowId  固定流程 UUID
     * @return 尚未过期的已提交结果；不存在或未完成时返回空
     */
    Optional<PublicAccountOperationResult> completed(String tenant, String purpose, String flowId);
}
