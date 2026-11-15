package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 菜单属性 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface MenuAttributeConvert {

    MenuAttributeConvert INSTANCE = Mappers.getMapper(MenuAttributeConvert.class);

    /**
     * menuAttributeDto转换为MenuAttribute
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @return MenuAttribute
     */
    MenuAttribute convertMenuAttribute(MenuAttributeDTO menuAttributeDto);

    /**
     * menuAttributeSaveDto转换为MenuAttribute
     *
     * @param menuAttributeSaveDto 菜单属性保存对象
     * @return MenuAttribute
     */
    MenuAttribute convertMenuAttribute(MenuAttributeSaveDTO menuAttributeSaveDto);

    /**
     * menuAttributeUpdateDto转换为MenuAttribute
     *
     * @param menuAttributeUpdateDto 菜单属性更新对象
     * @return MenuAttribute
     */
    MenuAttribute convertMenuAttribute(MenuAttributeUpdateDTO menuAttributeUpdateDto);

    /**
     * MenuAttribute转换为MenuAttributeVO
     *
     * @param menuAttribute 菜单属性DTO对象
     * @return MenuAttributeVO
     */
    MenuAttributeVO convertMenuAttributeVo(MenuAttribute menuAttribute);

    /**
     * menuAttribute列表转换为MenuAttributeVO列表
     *
     * @param menuAttributeList 菜单属性列表
     * @return List<MenuAttributeVO>
     */
    List<MenuAttributeVO> convertMenuAttributeVoList(List<MenuAttribute> menuAttributeList);

    /**
     * 菜单属性分页对象转换为MenuAttributeVO分页对象
     *
     * @param menuAttributePage 菜单属性分页对象
     * @return Page<MenuAttributeVO>
     */
    Page<MenuAttributeVO> convertMenuAttributeVoPage(Page<MenuAttribute> menuAttributePage);
}
