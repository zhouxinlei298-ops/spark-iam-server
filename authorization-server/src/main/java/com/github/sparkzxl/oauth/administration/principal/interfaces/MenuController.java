package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.MenuService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 菜单 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/menu")
@Api(tags = {"菜单管理"})
@RequiredArgsConstructor
public class MenuController {

    private final MenuService menuService;

    /**
     * 菜单分页查询。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param menuDto 菜单请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "菜单分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "菜单分页查询")
    @PostMapping("/page")
    public Page<MenuVO> menuPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                 @RequestBody MenuDTO menuDto) {
        return menuService.page(new Page<>(current, size), menuDto);
    }

    /**
     * 查询菜单列表。
     *
     * @param menuDto 菜单请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "菜单列表查询", httpMethod = "POST", response = MenuVO.class)
    @HttpRequestLog(value = "菜单列表查询")
    @PostMapping("/list")
    public List<MenuVO> menuList(@RequestBody MenuDTO menuDto) {
        return menuService.list(menuDto);
    }

    /**
     * 获取菜单（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "菜单详情查询", httpMethod = "GET", response = MenuVO.class)
    @HttpRequestLog(value = "菜单详情查询")
    @GetMapping("/getById")
    public MenuVO getMenuById(@RequestParam(value = "id") Long id) {
        return menuService.getById(id);
    }

    /**
     * 保存菜单。
     *
     * @param menuSaveDto 菜单保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "菜单新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "菜单新增")
    @OptLogRecord(category = "菜单", template = "新增菜单「#{[label]}」")
    @PostMapping("/save")
    public Boolean saveMenu(@Validated @RequestBody MenuSaveDTO menuSaveDto) {
        return menuService.save(menuSaveDto);
    }

    /**
     * 更新菜单。
     *
     * @param menuUpdateDto 菜单更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "菜单修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "菜单修改")
    @OptLogRecord(bizNo = "#p0.id", category = "菜单", template = "修改菜单「#{[label]}」")
    @PostMapping("/update")
    public Boolean updateMenu(@Validated @RequestBody MenuUpdateDTO menuUpdateDto) {
        return menuService.updateById(menuUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "菜单删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "菜单删除")
    @OptLogRecord(bizNo = "#p0", category = "菜单", template = "删除菜单")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return menuService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "菜单批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "菜单批量删除")
    @OptLogRecord(category = "菜单", template = "批量删除菜单")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return menuService.deleteBatchByIds(deleteDto);
    }

    /**
     * 路由。
     *
     * @param appId      应用ID
     * @param roleIdList 角色ID列表
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "用户路由菜单")
    @HttpRequestLog(value = "用户路由菜单")
    @GetMapping("/routers")
    public List<MenuInfoTree> routers(@RequestParam(value = "appId") String appId,
                                      @RequestParam(value = "roleIdList") List<Long> roleIdList) {
        return menuService.routers(appId, roleIdList);
    }

    /**
     * 查询菜单树列表。
     *
     * @param menuDto 菜单请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询所有菜单资源列表")
    @HttpRequestLog(value = "查询所有菜单资源列表")
    @GetMapping("/treeList")
    public List<MenuInfoTree> findMenuTreeList(MenuDTO menuDto) {
        return menuService.findMenuTreeList(menuDto);
    }

    /**
     * 查询all菜单树列表。
     *
     * @param menuDto 菜单请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询全量菜单列表")
    @HttpRequestLog(value = "查询全量菜单列表")
    @GetMapping("/fullTree")
    public List<MenuInfoTree> allMenuTreeList(MenuDTO menuDto) {
        return menuService.allMenuTreeList(menuDto);
    }

    /**
     * 导入菜单文件。
     *
     * @param file 文件参数
     * @return 是否成功
     */
    @ApiOperation(value = "菜单导入", httpMethod = "POST", response = Boolean.class)
    @OptLogRecord(category = "菜单", template = "导入菜单")
    @PostMapping("/import")
    public Boolean importMenuFile(MultipartFile file) throws IOException {
        return menuService.importMenuFile(file);
    }

    /**
     * 导出数据。
     *
     * @param menuDto  菜单请求参数
     * @param response 响应参数
     */
    @ApiOperation(value = "菜单导出", httpMethod = "POST", response = void.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody MenuDTO menuDto, HttpServletResponse response) {
        menuService.exportData(menuDto, response);
    }

}
