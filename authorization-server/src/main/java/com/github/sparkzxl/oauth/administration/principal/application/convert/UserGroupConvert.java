package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserGroup;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 用户组 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Mapper
public interface UserGroupConvert {

    UserGroupConvert INSTANCE = Mappers.getMapper(UserGroupConvert.class);

    /**
     * userGroupDto转换为UserGroup
     *
     * @param userGroupDto 用户组DTO对象
     * @return UserGroup
     */
    UserGroup convertUserGroup(UserGroupDTO userGroupDto);

    /**
     * userGroupSaveDto转换为UserGroup
     *
     * @param userGroupSaveDto 用户组保存对象
     * @return UserGroup
     */
    UserGroup convertUserGroup(UserGroupSaveDTO userGroupSaveDto);

    /**
     * userGroupUpdateDto转换为UserGroup
     *
     * @param userGroupUpdateDto 用户组更新对象
     * @return UserGroup
     */
    UserGroup convertUserGroup(UserGroupUpdateDTO userGroupUpdateDto);

    /**
     * UserGroup转换为UserGroupVO
     *
     * @param userGroup 用户组DTO对象
     * @return UserGroupVO
     */
    UserGroupVO convertUserGroupVo(UserGroup userGroup);

    /**
     * userGroup列表转换为UserGroupVO列表
     *
     * @param userGroupList 用户组列表
     * @return List<UserGroupVO>
     */
    List<UserGroupVO> convertUserGroupVoList(List<UserGroup> userGroupList);

    /**
     * 用户组分页对象转换为UserGroupVO分页对象
     *
     * @param userGroupPage 用户组分页对象
     * @return Page<UserGroupVO>
     */
    Page<UserGroupVO> convertUserGroupVoPage(Page<UserGroup> userGroupPage);
}
