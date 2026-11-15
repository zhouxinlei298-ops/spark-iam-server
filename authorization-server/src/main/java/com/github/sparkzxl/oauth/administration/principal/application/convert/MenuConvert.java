package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuNode;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 菜单 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface MenuConvert {

    MenuConvert INSTANCE = Mappers.getMapper(MenuConvert.class);

    /**
     * menuDto转换为Menu
     *
     * @param menuDto 菜单DTO对象
     * @return Menu
     */
    Menu convertMenu(MenuDTO menuDto);

    /**
     * menuSaveDto转换为Menu
     *
     * @param menuSaveDto 菜单保存对象
     * @return Menu
     */
    Menu convertMenu(MenuSaveDTO menuSaveDto);

    /**
     * menuUpdateDto转换为Menu
     *
     * @param menuUpdateDto 菜单更新对象
     * @return Menu
     */
    Menu convertMenu(MenuUpdateDTO menuUpdateDto);

    /**
     * MenuInfoTree转换为Menu
     *
     * @param menuInfoTree 菜单Tree对象
     * @return Menu
     */
    Menu convertMenu(MenuInfoTree menuInfoTree);

    /**
     * Menu转换为MenuVO
     *
     * @param menu 菜单DTO对象
     * @return MenuVO
     */
    MenuVO convertMenuVo(Menu menu);

    /**
     * menu列表转换为MenuVO列表
     *
     * @param menuList 菜单列表
     * @return List<MenuVO>
     */
    List<MenuVO> convertMenuVoList(List<Menu> menuList);

    /**
     * 菜单分页对象转换为MenuVO分页对象
     *
     * @param page 菜单分页对象
     * @return Page<MenuVO>
     */
    Page<MenuVO> convertMenuVoPage(Page<Menu> page);

    /**
     * 转换菜单信息树。
     *
     * @param menu 菜单参数
     * @return 处理结果
     */
    MenuInfoTree convertToMenuInfoTree(Menu menu);

    /**
     * 转换菜单信息树列表。
     *
     * @param menuList 菜单列表
     * @return 结果列表，无匹配记录时为空
     */
    List<MenuInfoTree> convertToMenuInfoTreeList(List<Menu> menuList);

    /**
     * 转换菜单节点。
     *
     * @param menuInfoTree 菜单信息树参数
     * @return 处理结果
     */
    MenuNode convertMenuNode(MenuInfoTree menuInfoTree);

    /**
     * 转换菜单节点列表。
     *
     * @param menuTreeList 菜单树列表
     * @return 结果列表，无匹配记录时为空
     */
    List<MenuNode> convertMenuNodeList(List<MenuInfoTree> menuTreeList);
}
