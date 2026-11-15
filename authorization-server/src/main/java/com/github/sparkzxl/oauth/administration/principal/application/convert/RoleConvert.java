package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleResourceVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleResource;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 角色信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface RoleConvert {

    RoleConvert INSTANCE = Mappers.getMapper(RoleConvert.class);

    /**
     * roleDto转换为Role
     *
     * @param roleDto 角色信息DTO对象
     * @return Role
     */
    Role convertRole(RoleDTO roleDto);

    /**
     * roleSaveDto转换为Role
     *
     * @param roleSaveDto 角色信息保存对象
     * @return Role
     */
    Role convertRole(RoleSaveDTO roleSaveDto);

    /**
     * roleUpdateDto转换为Role
     *
     * @param roleUpdateDto 角色信息更新对象
     * @return Role
     */
    Role convertRole(RoleUpdateDTO roleUpdateDto);

    /**
     * Role转换为RoleVO
     *
     * @param role 角色信息DTO对象
     * @return RoleVO
     */
    RoleVO convertRoleVo(Role role);

    /**
     * role列表转换为RoleVO列表
     *
     * @param roleList 角色信息列表
     * @return List<RoleVO>
     */
    List<RoleVO> convertRoleVoList(List<Role> roleList);

    /**
     * 角色信息分页对象转换为RoleVO分页对象
     *
     * @param page 角色信息分页对象
     * @return Page<RoleVO>
     */
    Page<RoleVO> convertRoleVoPage(Page<Role> page);

    /**
     * 转换角色资源VO。
     *
     * @param roleResource 角色资源参数
     * @return 结果对象
     */
    RoleResourceVO convertRoleResourceVO(RoleResource roleResource);

    /**
     * 转换角色信息列表。
     *
     * @param roleList 角色列表
     * @return 结果列表，无匹配记录时为空
     */
    List<RoleInfo> convertRoleInfoList(List<Role> roleList);

    /**
     * 转换角色信息。
     *
     * @param role 角色参数
     * @return 处理结果
     */
    RoleInfo convertRoleInfo(Role role);
}
