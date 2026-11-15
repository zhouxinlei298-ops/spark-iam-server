package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;

/**
 * <p>
 * 全局Scope目录 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
public interface OauthScopeRepository extends IService<OauthScope> {

    /**
     * 查询作用域编码列表。
     *
     * @param scopeCodes 作用域编码参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OauthScope> listByScopeCodes(Collection<String> scopeCodes);

    /**
     * 查询同意必填作用域编码列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    Set<String> listConsentRequiredScopeCodes();

    /**
     * 查询发现启用作用域编码列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    Set<String> listDiscoveryEnabledScopeCodes();

    /**
     * 查询Hidden从同意作用域编码列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    Set<String> listHiddenFromConsentScopeCodes();

}
