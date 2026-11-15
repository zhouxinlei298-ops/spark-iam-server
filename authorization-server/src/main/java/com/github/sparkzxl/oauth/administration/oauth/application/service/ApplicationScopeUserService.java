package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.RestrictLoginVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationScopeUser;

/**
 * <p>
 * 应用授权用户 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
public interface ApplicationScopeUserService {


    /**
     * 应用授权用户分页条件查询
     *
     * @param page                     分页入参
     * @param applicationScopeUserDto 应用授权用户DTO分页查询对象
     * @return Page<ApplicationScopeUserVO>
     */
    Page<ApplicationScopeUserVO> page(Page<ApplicationScopeUser> page, ApplicationScopeUserDTO applicationScopeUserDto);


    /**
     * 应用授权用户集合条件查询
     *
     * @param applicationScopeUserDto 应用授权用户DTO查询对象
     * @return List<ApplicationScopeUserVO>
     */
    List<ApplicationScopeUserVO> list(ApplicationScopeUserDTO applicationScopeUserDto);


    /**
     * 根据id查询应用授权用户
     *
     * @param id id
     * @return ApplicationScopeUserVO
     */
    ApplicationScopeUserVO getById(Long id);

    /**
     * 新增应用授权用户
     *
     * @param applicationScopeUserSaveDto 应用授权用户新增DTO
     * @return boolean
     */
    boolean save(ApplicationScopeUserSaveDTO applicationScopeUserSaveDto);

    /**
     * 根据id删除应用授权用户
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 检查用户是否允许登录
     *
     * @param appId    应用ID
     * @param username 账号
     * @return RestrictLoginVO
     */
    RestrictLoginVO checkUserRestrictLogin(String appId, String username);
}
