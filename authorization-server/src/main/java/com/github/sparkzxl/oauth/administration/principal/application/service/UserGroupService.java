package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserGroup;

/**
 * <p>
 * 用户组 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
public interface UserGroupService {


    /**
     * 用户组分页条件查询
     *
     * @param page          分页入参
     * @param userGroupDto 用户组DTO分页查询对象
     * @return Page<UserGroupVO>
     */
    Page<UserGroupVO> page(Page<UserGroup> page, UserGroupDTO userGroupDto);


    /**
     * 用户组集合条件查询
     *
     * @param userGroupDto 用户组DTO查询对象
     * @return List<UserGroupVO>
     */
    List<UserGroupVO> list(UserGroupDTO userGroupDto);


    /**
     * 根据id查询用户组
     *
     * @param id id
     * @return UserGroupVO
     */
    UserGroupVO getById(Long id);

    /**
     * 新增用户组
     *
     * @param userGroupSaveDto 用户组新增DTO
     * @return boolean
     */
    boolean save(UserGroupSaveDTO userGroupSaveDto);


    /**
     * 修改用户组
     *
     * @param userGroupUpdateDto 用户组修改DTO
     * @return boolean
     */
    boolean updateById(UserGroupUpdateDTO userGroupUpdateDto);


    /**
     * 根据id删除用户组
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
