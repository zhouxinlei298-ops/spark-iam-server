package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 用户属性 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface UserAttributeConvert {

    UserAttributeConvert INSTANCE = Mappers.getMapper(UserAttributeConvert.class);

    /**
     * userAttributeDto转换为UserAttribute
     *
     * @param userAttributeDto 用户属性DTO对象
     * @return UserAttribute
     */
    UserAttribute convertUserAttribute(UserAttributeDTO userAttributeDto);

    /**
     * userAttributeSaveDto转换为UserAttribute
     *
     * @param userAttributeSaveDto 用户属性保存对象
     * @return UserAttribute
     */
    UserAttribute convertUserAttribute(UserAttributeSaveDTO userAttributeSaveDto);

    /**
     * userAttributeUpdateDto转换为UserAttribute
     *
     * @param userAttributeUpdateDto 用户属性更新对象
     * @return UserAttribute
     */
    UserAttribute convertUserAttribute(UserAttributeUpdateDTO userAttributeUpdateDto);

    /**
     * UserAttribute转换为UserAttributeVO
     *
     * @param userAttribute 用户属性DTO对象
     * @return UserAttributeVO
     */
    UserAttributeVO convertUserAttributeVo(UserAttribute userAttribute);

    /**
     * userAttribute列表转换为UserAttributeVO列表
     *
     * @param userAttributeList 用户属性列表
     * @return List<UserAttributeVO>
     */
    List<UserAttributeVO> convertUserAttributeVoList(List<UserAttribute> userAttributeList);

    /**
     * 用户属性分页对象转换为UserAttributeVO分页对象
     *
     * @param userAttributePage 用户属性分页对象
     * @return Page<UserAttributeVO>
     */
    Page<UserAttributeVO> convertUserAttributeVoPage(Page<UserAttribute> userAttributePage);
}
