package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;

/**
 * <p>
 * 用户属性 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface UserAttributeService {


    /**
     * 用户属性分页条件查询
     *
     * @param page              分页入参
     * @param userAttributeDto 用户属性DTO分页查询对象
     * @return Page<UserAttributeVO>
     */
    Page<UserAttributeVO> page(Page<UserAttribute> page, UserAttributeDTO userAttributeDto);


    /**
     * 用户属性集合条件查询
     *
     * @param userAttributeDto 用户属性DTO查询对象
     * @return List<UserAttributeVO>
     */
    List<UserAttributeVO> list(UserAttributeDTO userAttributeDto);


    /**
     * 根据id查询用户属性
     *
     * @param id id
     * @return UserAttributeVO
     */
    UserAttributeVO getById(Long id);

    /**
     * 新增用户属性
     *
     * @param userAttributeSaveDto 用户属性新增DTO
     * @return boolean
     */
    boolean save(UserAttributeSaveDTO userAttributeSaveDto);


    /**
     * 修改用户属性
     *
     * @param userAttributeUpdateDto 用户属性修改DTO
     * @return boolean
     */
    boolean updateById(UserAttributeUpdateDTO userAttributeUpdateDto);


    /**
     * 根据id删除用户属性
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
