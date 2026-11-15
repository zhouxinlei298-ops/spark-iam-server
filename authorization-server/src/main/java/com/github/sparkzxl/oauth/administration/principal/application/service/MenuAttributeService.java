package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;

/**
 * <p>
 * 菜单属性 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface MenuAttributeService {


    /**
     * 菜单属性分页条件查询
     *
     * @param page              分页入参
     * @param menuAttributeDto 菜单属性DTO分页查询对象
     * @return Page<MenuAttributeVO>
     */
    Page<MenuAttributeVO> page(Page<MenuAttribute> page, MenuAttributeDTO menuAttributeDto);


    /**
     * 菜单属性集合条件查询
     *
     * @param menuAttributeDto 菜单属性DTO查询对象
     * @return List<MenuAttributeVO>
     */
    List<MenuAttributeVO> list(MenuAttributeDTO menuAttributeDto);


    /**
     * 根据id查询菜单属性
     *
     * @param id id
     * @return MenuAttributeVO
     */
    MenuAttributeVO getById(Long id);

    /**
     * 新增菜单属性
     *
     * @param menuAttributeSaveDto 菜单属性新增DTO
     * @return boolean
     */
    boolean save(MenuAttributeSaveDTO menuAttributeSaveDto);


    /**
     * 修改菜单属性
     *
     * @param menuAttributeUpdateDto 菜单属性修改DTO
     * @return boolean
     */
    boolean updateById(MenuAttributeUpdateDTO menuAttributeUpdateDto);


    /**
     * 根据id删除菜单属性
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
