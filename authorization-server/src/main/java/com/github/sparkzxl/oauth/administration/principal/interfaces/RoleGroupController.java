package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleGroupService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 角色组 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/role-group")
@Api(tags = {"角色组管理"})
@RequiredArgsConstructor
public class RoleGroupController {

    private final RoleGroupService roleGroupService;

    /**
     * 角色组分页查询。
     *
     * @param current      当前页
     * @param size         每页数量
     * @param roleGroupDto 角色组请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "角色组分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "角色组分页查询")
    @PostMapping("/page")
    public Page<RoleGroupVO> roleGroupPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                           @RequestBody RoleGroupDTO roleGroupDto) {
        return roleGroupService.page(new Page<>(current, size), roleGroupDto);
    }

    /**
     * 查询角色组列表。
     *
     * @param roleGroupDto 角色组请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "角色组列表查询", httpMethod = "POST", response = RoleGroupVO.class)
    @HttpRequestLog(value = "角色组列表查询")
    @PostMapping("/list")
    public List<RoleGroupVO> roleGroupList(@RequestBody RoleGroupDTO roleGroupDto) {
        return roleGroupService.list(roleGroupDto);
    }

    /**
     * 获取角色组（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "角色组详情查询", httpMethod = "GET", response = RoleGroupVO.class)
    @HttpRequestLog(value = "角色组详情查询")
    @GetMapping("/getById")
    public RoleGroupVO getRoleGroupById(@RequestParam(value = "id") Long id) {
        return roleGroupService.getById(id);
    }

    /**
     * 保存角色组。
     *
     * @param roleGroupSaveDto 角色组保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "角色组新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "角色组新增")
    @PostMapping("/save")
    public Boolean saveRoleGroup(@Validated @RequestBody RoleGroupSaveDTO roleGroupSaveDto) {
        return roleGroupService.save(roleGroupSaveDto);
    }

    /**
     * 更新角色组。
     *
     * @param roleGroupUpdateDto 角色组更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "角色组修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "角色组修改")
    @PostMapping("/update")
    public Boolean updateRoleGroup(@Validated @RequestBody RoleGroupUpdateDTO roleGroupUpdateDto) {
        return roleGroupService.updateById(roleGroupUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "角色组删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "角色组删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return roleGroupService.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return roleGroupService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param roleGroupDto 角色组导出DTO
     * @param response     响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody RoleGroupDTO roleGroupDto, HttpServletResponse response) {
        roleGroupService.exportData(roleGroupDto, response);
    }

}
