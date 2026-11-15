package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationScopeUser;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用授权用户 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Mapper
public interface ApplicationScopeUserConvert {

    ApplicationScopeUserConvert INSTANCE = Mappers.getMapper(ApplicationScopeUserConvert.class);

    /**
     * applicationScopeUserDto转换为ApplicationScopeUser
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @return ApplicationScopeUser
     */
    ApplicationScopeUser convertApplicationScopeUser(ApplicationScopeUserDTO applicationScopeUserDto);

    /**
     * applicationScopeUserSaveDto转换为ApplicationScopeUser
     *
     * @param applicationScopeUserSaveDto 应用授权用户保存对象
     * @return ApplicationScopeUser
     */
    ApplicationScopeUser convertApplicationScopeUser(ApplicationScopeUserSaveDTO applicationScopeUserSaveDto);

    /**
     * ApplicationScopeUser转换为ApplicationScopeUserVO
     *
     * @param applicationScopeUser 应用授权用户DTO对象
     * @return ApplicationScopeUserVO
     */
    ApplicationScopeUserVO convertApplicationScopeUserVo(ApplicationScopeUser applicationScopeUser);

    /**
     * applicationScopeUser列表转换为ApplicationScopeUserVO列表
     *
     * @param applicationScopeUserList 应用授权用户列表
     * @return List<ApplicationScopeUserVO>
     */
    List<ApplicationScopeUserVO> convertApplicationScopeUserVoList(List<ApplicationScopeUser> applicationScopeUserList);

    /**
     * 应用授权用户分页对象转换为ApplicationScopeUserVO分页对象
     *
     * @param applicationScopeUserPage 应用授权用户分页对象
     * @return Page<ApplicationScopeUserVO>
     */
    Page<ApplicationScopeUserVO> convertApplicationScopeUserVoPage(Page<ApplicationScopeUser> applicationScopeUserPage);
}
