package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;

/**
 * <p>
 * 组织 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface OrganizationRepository extends SuperCacheService<Organization> {

    /**
     * 根据组织ID更新组织信息
     *
     * @param organization 组织信息
     * @return boolean
     */
    boolean updateEntityById(Organization organization);

    /**
     * 删除组织
     *
     * @param id 组织id
     * @return boolean
     */
    boolean deleteOrganization(Long id);

    /**
     * 批量删除组织
     *
     * @param idList 组织id列表
     * @return boolean
     */
    boolean deleteBatchOrganization(List<Long> idList);

    /**
     * 根据组织类型删除组织信息
     *
     * @param organizationType 组织类型
     */
    void deleteByOrganizationType(String organizationType);
}
