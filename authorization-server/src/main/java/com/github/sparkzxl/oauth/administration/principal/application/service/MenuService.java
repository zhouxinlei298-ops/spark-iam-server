package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 菜单 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface MenuService {


    /**
     * 菜单分页条件查询
     *
     * @param page     分页入参
     * @param menuDto 菜单DTO分页查询对象
     * @return Page<MenuVO>
     */
    Page<MenuVO> page(Page<Menu> page, MenuDTO menuDto);


    /**
     * 菜单集合条件查询
     *
     * @param menuDto 菜单DTO查询对象
     * @return List<MenuVO>
     */
    List<MenuVO> list(MenuDTO menuDto);


    /**
     * 根据id查询菜单
     *
     * @param id id
     * @return MenuVO
     */
    MenuVO getById(Long id);

    /**
     * 根据用户ID和应用ID查询菜单信息
     *
     * @param appId      应用ID
     * @param roleIdList 角色ID列表
     * @return List<MenuInfoTree>
     */
    List<MenuInfoTree> routers(String appId, List<Long> roleIdList);

    /**
     * 查询菜单树列表（按钮，资源分开）
     *
     * @param menuDto 菜单DTO对象
     * @return List<MenuInfoTree>
     */
    List<MenuInfoTree> findMenuTreeList(MenuDTO menuDto);

    /**
     * 查询全部菜单树列表（按钮，资源分开）
     *
     * @param menuDto 菜单DTO对象
     * @return List<MenuInfoTree>
     */
    List<MenuInfoTree> allMenuTreeList(MenuDTO menuDto);

    /**
     * 新增菜单
     *
     * @param menuSaveDto 菜单新增DTO
     * @return boolean
     */
    boolean save(MenuSaveDTO menuSaveDto);


    /**
     * 修改菜单
     *
     * @param menuUpdateDto 菜单修改DTO
     * @return boolean
     */
    boolean updateById(MenuUpdateDTO menuUpdateDto);


    /**
     * 根据id删除菜单
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);


    /**
     * 导入菜单文件
     *
     * @param file 菜单文件
     * @return boolean
     */
    boolean importMenuFile(MultipartFile file) throws IOException;

    /**
     * 菜单JSON导出
     *
     * @param menuDto  菜单DTO对象
     * @param response 响应对象
     */
    void exportData(MenuDTO menuDto, HttpServletResponse response);
}
