package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthorityDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthoritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthorityUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthorityVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 角色资源 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface RoleAuthorityConvert {

    RoleAuthorityConvert INSTANCE = Mappers.getMapper(RoleAuthorityConvert.class);

    /**
     * roleAuthorityDto转换为RoleAuthority
     *
     * @param roleAuthorityDto 角色资源DTO对象
     * @return RoleAuthority
     */
    RoleAuthority convertRoleAuthority(RoleAuthorityDTO roleAuthorityDto);

    /**
     * roleAuthoritySaveDto转换为RoleAuthority
     *
     * @param roleAuthoritySaveDto 角色资源保存对象
     * @return RoleAuthority
     */
    RoleAuthority convertRoleAuthority(RoleAuthoritySaveDTO roleAuthoritySaveDto);

    /**
     * roleAuthorityUpdateDto转换为RoleAuthority
     *
     * @param roleAuthorityUpdateDto 角色资源更新对象
     * @return RoleAuthority
     */
    RoleAuthority convertRoleAuthority(RoleAuthorityUpdateDTO roleAuthorityUpdateDto);

    /**
     * RoleAuthority转换为RoleAuthorityVO
     *
     * @param roleAuthority 角色资源DTO对象
     * @return RoleAuthorityVO
     */
    RoleAuthorityVO convertRoleAuthorityVo(RoleAuthority roleAuthority);

    /**
     * roleAuthority列表转换为RoleAuthorityVO列表
     *
     * @param roleAuthorityList 角色资源列表
     * @return List<RoleAuthorityVO>
     */
    List<RoleAuthorityVO> convertRoleAuthorityVoList(List<RoleAuthority> roleAuthorityList);

    /**
     * 角色资源分页对象转换为RoleAuthorityVO分页对象
     *
     * @param page 角色资源分页对象
     * @return Page<RoleAuthorityVO>
     */
    Page<RoleAuthorityVO> convertRoleAuthorityVoPage(Page<RoleAuthority> page);
}
