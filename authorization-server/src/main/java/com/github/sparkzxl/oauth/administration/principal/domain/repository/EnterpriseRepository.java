package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;

/**
 * <p>
 * 企业信息表 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
public interface EnterpriseRepository extends SuperCacheService<Enterprise> {

    /**
     * 根据统一社会信用代码查询企业信息
     *
     * @param socialCreditCode 统一社会信用代码
     * @return Enterprise
     */
    Enterprise getBySocialCreditCode(String socialCreditCode);

    /**
     * 根据统一社会信用代码列表查询企业信息列表
     *
     * @param socialCreditCodeList 统一社会信用代码列表
     * @return List<Enterprise>
     */
    List<Enterprise> listBySocialCreditCode(List<String> socialCreditCodeList);

    /**
     * 查询已缓存的企业信息数据
     *
     * @return List<Enterprise>
     */
    List<Enterprise> cacheList();

    /**
     * 企业缓存
     *
     * @return Boolean
     */
    Boolean enterpriseCache();
}
