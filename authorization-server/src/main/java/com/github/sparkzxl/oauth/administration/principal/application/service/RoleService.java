package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;

/**
 * <p>
 * 角色信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface RoleService {


    /**
     * 角色信息分页条件查询
     *
     * @param page     分页入参
     * @param roleDto 角色信息DTO分页查询对象
     * @return Page<RoleVO>
     */
    Page<RoleVO> page(Page<Role> page, RoleDTO roleDto);


    /**
     * 角色信息集合条件查询
     *
     * @param roleDto 角色信息DTO查询对象
     * @return List<RoleVO>
     */
    List<RoleVO> list(RoleDTO roleDto);

    /**
     * 查询角色普通管理展示列表。
     *
     * @param roleDto 角色查询对象
     * @return 角色展示列表，最多返回 500 条主记录
     */
    List<RoleVO> listForManagement(RoleDTO roleDto);


    /**
     * 根据id查询角色信息
     *
     * @param id id
     * @return RoleVO
     */
    RoleVO getById(Long id);

    /**
     * 新增角色信息
     *
     * @param roleSaveDto 角色信息新增DTO
     * @return Long
     */
    Long save(RoleSaveDTO roleSaveDto);


    /**
     * 修改角色信息
     *
     * @param roleUpdateDto 角色信息修改DTO
     * @return Long
     */
    Long updateById(RoleUpdateDTO roleUpdateDto);


    /**
     * 根据id删除角色信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);
}
