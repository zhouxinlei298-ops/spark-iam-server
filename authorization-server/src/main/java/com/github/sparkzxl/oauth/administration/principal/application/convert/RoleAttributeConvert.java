package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 角色属性 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface RoleAttributeConvert {

    RoleAttributeConvert INSTANCE = Mappers.getMapper(RoleAttributeConvert.class);

    /**
     * roleAttributeDto转换为RoleAttribute
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @return RoleAttribute
     */
    RoleAttribute convertRoleAttribute(RoleAttributeDTO roleAttributeDto);

    /**
     * roleAttributeSaveDto转换为RoleAttribute
     *
     * @param roleAttributeSaveDto 角色属性保存对象
     * @return RoleAttribute
     */
    RoleAttribute convertRoleAttribute(RoleAttributeSaveDTO roleAttributeSaveDto);

    /**
     * roleAttributeUpdateDto转换为RoleAttribute
     *
     * @param roleAttributeUpdateDto 角色属性更新对象
     * @return RoleAttribute
     */
    RoleAttribute convertRoleAttribute(RoleAttributeUpdateDTO roleAttributeUpdateDto);

    /**
     * RoleAttribute转换为RoleAttributeVO
     *
     * @param roleAttribute 角色属性DTO对象
     * @return RoleAttributeVO
     */
    RoleAttributeVO convertRoleAttributeVo(RoleAttribute roleAttribute);

    /**
     * roleAttribute列表转换为RoleAttributeVO列表
     *
     * @param roleAttributeList 角色属性列表
     * @return List<RoleAttributeVO>
     */
    List<RoleAttributeVO> convertRoleAttributeVoList(List<RoleAttribute> roleAttributeList);

    /**
     * 角色属性分页对象转换为RoleAttributeVO分页对象
     *
     * @param roleAttributePage 角色属性分页对象
     * @return Page<RoleAttributeVO>
     */
    Page<RoleAttributeVO> convertRoleAttributeVoPage(Page<RoleAttribute> roleAttributePage);
}
