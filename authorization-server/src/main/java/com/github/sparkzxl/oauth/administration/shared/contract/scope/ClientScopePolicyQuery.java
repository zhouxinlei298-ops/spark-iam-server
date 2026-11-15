package com.github.sparkzxl.oauth.administration.shared.contract.scope;

import java.util.List;

/**
 * OAuth 管理数据的同步协议读取边界。
 * <p>data owner: administration.oauth；consumer: IAM authorization。
 * 沿用原仓储过滤、排序及事务读取规则，不缓存；数据源异常直接传播。
 * 缺失元数据不代表授予 Scope，授权、Consent 和降级决策仍归运行时。
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface ClientScopePolicyQuery {

    /**
     * 查询客户端参与协议决策所需的 Scope 策略。
     *
     * @param appId 应用 ID
     * @return 客户端 Scope 策略快照列表
     */
    List<ClientScopePolicySnapshot> listByAppIdForProtocol(String appId);
}
