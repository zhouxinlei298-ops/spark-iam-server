package com.github.sparkzxl.oauth.bff.domain.port;

/**
 * <p>兼容别名：退出事务的唯一契约属于 SparkIAM 框架。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see com.github.sparkzxl.iam.bff.BffLogoutTransactionStore
 * @since 2026-10-09
 */
@Deprecated
public interface BffLogoutTransactionStore extends com.github.sparkzxl.iam.bff.BffLogoutTransactionStore {
    // 仅保留包名兼容；新增代码必须依赖框架契约。
}
