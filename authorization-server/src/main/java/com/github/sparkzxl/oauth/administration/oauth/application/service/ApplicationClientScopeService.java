package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;

/**
 * <p>
 * 客户端Scope关联表 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationClientScopeService {


    /**
     * 客户端Scope关联表分页条件查询
     *
     * @param page                       分页入参
     * @param applicationClientScopeDto 客户端Scope关联表DTO分页查询对象
     * @return Page<ApplicationClientScopeVO>
     */
    Page<ApplicationClientScopeVO> page(Page<ApplicationClientScope> page, ApplicationClientScopeDTO applicationClientScopeDto);


    /**
     * 客户端Scope关联表集合条件查询
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO查询对象
     * @return List<ApplicationClientScopeVO>
     */
    List<ApplicationClientScopeVO> list(ApplicationClientScopeDTO applicationClientScopeDto);


    /**
     * 根据id查询客户端Scope关联表
     *
     * @param id id
     * @return ApplicationClientScopeVO
     */
    ApplicationClientScopeVO getById(Long id);

    /**
     * 新增客户端Scope关联表
     *
     * @param applicationClientScopeSaveDto 客户端Scope关联表新增DTO
     * @return boolean
     */
    boolean save(ApplicationClientScopeSaveDTO applicationClientScopeSaveDto);


    /**
     * 修改客户端Scope关联表
     *
     * @param applicationClientScopeUpdateDto 客户端Scope关联表修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto);


    /**
     * 根据id删除客户端Scope关联表
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
