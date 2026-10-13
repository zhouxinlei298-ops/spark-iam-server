package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationScope;

/**
 * <p>
 * 组织范围 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
public interface OrganizationScopeService {


    /**
     * 组织范围分页条件查询
     *
     * @param page                  分页入参
     * @param organizationScopeDto: 组织范围DTO分页查询对象
     * @return Page<OrganizationScopeVO>
     */
    Page<OrganizationScopeVO> page(Page<OrganizationScope> page, OrganizationScopeDTO organizationScopeDto);


    /**
     * 组织范围集合条件查询
     *
     * @param organizationScopeDto: 组织范围DTO查询对象
     * @return List<OrganizationScopeVO>
     */
    List<OrganizationScopeVO> list(OrganizationScopeDTO organizationScopeDto);

    /**
     * 新增组织范围
     *
     * @param organizationScopeSaveDto 组织范围新增DTO
     * @return boolean
     */
    boolean save(OrganizationScopeSaveDTO organizationScopeSaveDto);

    /**
     * 组织范围删除
     *
     * @param id 组织范围ID
     * @return Boolean
     */
    Boolean deleteById(Long id);
}
