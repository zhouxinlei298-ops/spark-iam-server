package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;

/**
 * <p>
 * 角色属性 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface RoleAttributeService {


    /**
     * 角色属性分页条件查询
     *
     * @param page              分页入参
     * @param roleAttributeDto 角色属性DTO分页查询对象
     * @return Page<RoleAttributeVO>
     */
    Page<RoleAttributeVO> page(Page<RoleAttribute> page, RoleAttributeDTO roleAttributeDto);


    /**
     * 角色属性集合条件查询
     *
     * @param roleAttributeDto 角色属性DTO查询对象
     * @return List<RoleAttributeVO>
     */
    List<RoleAttributeVO> list(RoleAttributeDTO roleAttributeDto);


    /**
     * 根据id查询角色属性
     *
     * @param id id
     * @return RoleAttributeVO
     */
    RoleAttributeVO getById(Long id);

    /**
     * 新增角色属性
     *
     * @param roleAttributeSaveDto 角色属性新增DTO
     * @return boolean
     */
    boolean save(RoleAttributeSaveDTO roleAttributeSaveDto);


    /**
     * 修改角色属性
     *
     * @param roleAttributeUpdateDto 角色属性修改DTO
     * @return boolean
     */
    boolean updateById(RoleAttributeUpdateDTO roleAttributeUpdateDto);


    /**
     * 根据id删除角色属性
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);
}
