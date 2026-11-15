package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 角色组 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-16
 */
@Mapper
public interface RoleGroupConvert {

    RoleGroupConvert INSTANCE = Mappers.getMapper(RoleGroupConvert.class);

    /**
     * roleGroupDto转换为RoleGroup
     *
     * @param roleGroupDto 角色组DTO对象
     * @return RoleGroup
     */
    RoleGroup convertRoleGroup(RoleGroupDTO roleGroupDto);

    /**
     * roleGroupSaveDto转换为RoleGroup
     *
     * @param roleGroupSaveDto 角色组保存对象
     * @return RoleGroup
     */
    RoleGroup convertRoleGroup(RoleGroupSaveDTO roleGroupSaveDto);

    /**
     * roleGroupUpdateDto转换为RoleGroup
     *
     * @param roleGroupUpdateDto 角色组更新对象
     * @return RoleGroup
     */
    RoleGroup convertRoleGroup(RoleGroupUpdateDTO roleGroupUpdateDto);

    /**
     * RoleGroup转换为RoleGroupVO
     *
     * @param roleGroup 角色组DTO对象
     * @return RoleGroupVO
     */
    RoleGroupVO convertRoleGroupVo(RoleGroup roleGroup);

    /**
     * roleGroup列表转换为RoleGroupVO列表
     *
     * @param roleGroupList 角色组列表
     * @return List<RoleGroupVO>
     */
    List<RoleGroupVO> convertRoleGroupVoList(List<RoleGroup> roleGroupList);

    /**
     * 角色组分页对象转换为RoleGroupVO分页对象
     *
     * @param roleGroupPage 角色组分页对象
     * @return Page<RoleGroupVO>
     */
    Page<RoleGroupVO> convertRoleGroupVoPage(Page<RoleGroup> roleGroupPage);
}
