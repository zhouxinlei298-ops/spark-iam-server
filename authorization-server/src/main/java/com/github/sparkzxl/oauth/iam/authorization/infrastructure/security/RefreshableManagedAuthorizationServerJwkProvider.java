package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

/**
 * <p>
 * 支持本节点受控刷新的运行时受管 JWK Provider。
 * </p>
 *
 * <p>刷新实现必须先完整校验新快照，成功后原子替换；失败时保留最后一个有效快照并暴露稳定错误类型。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public interface RefreshableManagedAuthorizationServerJwkProvider extends ManagedAuthorizationServerJwkProvider {

    /**
     * 重新加载并原子替换本节点快照。
     */
    void refresh();

    /**
     * 获取最后一次刷新失败的稳定错误类型。
     *
     * @return 无失败时返回 {@code null}
     */
    String lastRefreshError();
}
