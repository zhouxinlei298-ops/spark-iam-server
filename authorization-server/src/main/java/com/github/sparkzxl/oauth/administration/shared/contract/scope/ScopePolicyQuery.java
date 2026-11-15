package com.github.sparkzxl.oauth.administration.shared.contract.scope;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * OAuth 管理数据的同步协议读取边界。
 * <p>data owner: administration.oauth；consumer: IAM authorization。
 * 沿用原仓储过滤、排序及事务读取规则，不缓存；数据源异常直接传播。
 * 缺失元数据不代表授予 Scope，授权、Consent 和降级决策仍归运行时。
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface ScopePolicyQuery {

    /**
     * 按编码批量查询 Scope 策略。
     *
     * @param scopeCodes Scope 编码集合
     * @return Scope 策略快照列表
     */
    List<ScopePolicySnapshot> listByScopeCodes(Collection<String> scopeCodes);

    /**
     * 查询必须出现在 Consent 页的 Scope 编码。
     *
     * @return 要求用户确认的 Scope 编码集合
     */
    Set<String> listConsentRequiredScopeCodes();

    /**
     * 查询允许发布到 Discovery 的 Scope 编码。
     *
     * @return Discovery 可见的 Scope 编码集合
     */
    Set<String> listDiscoveryEnabledScopeCodes();

    /**
     * 查询从 Consent 页隐藏的 Scope 编码。
     *
     * @return Consent 不可见的 Scope 编码集合
     */
    Set<String> listHiddenFromConsentScopeCodes();
}
