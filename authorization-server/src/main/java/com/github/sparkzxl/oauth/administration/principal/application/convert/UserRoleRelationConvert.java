package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 用户角色关联表 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Mapper
public interface UserRoleRelationConvert {

    UserRoleRelationConvert INSTANCE = Mappers.getMapper(UserRoleRelationConvert.class);

    /**
     * userRoleRelationDto转换为UserRoleRelation
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @return UserRoleRelation
     */
    UserRoleRelation convertUserRoleRelation(UserRoleRelationDTO userRoleRelationDto);

    /**
     * userRoleRelationSaveDto转换为UserRoleRelation
     *
     * @param userRoleRelationSaveDto 用户角色关联表保存对象
     * @return UserRoleRelation
     */
    UserRoleRelation convertUserRoleRelation(UserRoleRelationSaveDTO userRoleRelationSaveDto);

    /**
     * userRoleRelationUpdateDto转换为UserRoleRelation
     *
     * @param userRoleRelationUpdateDto 用户角色关联表更新对象
     * @return UserRoleRelation
     */
    UserRoleRelation convertUserRoleRelation(UserRoleRelationUpdateDTO userRoleRelationUpdateDto);

    /**
     * UserRoleRelation转换为UserRoleRelationVO
     *
     * @param userRoleRelation 用户角色关联表DTO对象
     * @return UserRoleRelationVO
     */
    UserRoleRelationVO convertUserRoleRelationVo(UserRoleRelation userRoleRelation);

    /**
     * userRoleRelation列表转换为UserRoleRelationVO列表
     *
     * @param userRoleRelationList 用户角色关联表列表
     * @return List<UserRoleRelationVO>
     */
    List<UserRoleRelationVO> convertUserRoleRelationVoList(List<UserRoleRelation> userRoleRelationList);

    /**
     * 用户角色关联表分页对象转换为UserRoleRelationVO分页对象
     *
     * @param userRoleRelationPage 用户角色关联表分页对象
     * @return Page<UserRoleRelationVO>
     */
    Page<UserRoleRelationVO> convertUserRoleRelationVoPage(Page<UserRoleRelation> userRoleRelationPage);
}
