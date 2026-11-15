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
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 角色信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/role")
@Api(tags = {"角色信息管理"})
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    /**
     * 角色分页查询。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param roleDto 角色请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "角色信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "角色信息分页查询")
    @PostMapping("/page")
    public Page<RoleVO> rolePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                 @RequestBody RoleDTO roleDto) {
        return roleService.page(new Page<>(current, size), roleDto);
    }

    /**
     * 查询角色列表。
     *
     * @param roleDto 角色请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "角色信息列表查询", httpMethod = "POST", response = RoleVO.class)
    @HttpRequestLog(value = "角色信息列表查询")
    @PostMapping("/list")
    public List<RoleVO> roleList(@RequestBody RoleDTO roleDto) {
        return roleService.listForManagement(roleDto);
    }

    /**
     * 获取角色（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "角色信息详情查询", httpMethod = "GET", response = RoleVO.class)
    @HttpRequestLog(value = "角色信息详情查询")
    @GetMapping("/getById")
    public RoleVO getRoleById(@RequestParam(value = "id") Long id) {
        return roleService.getById(id);
    }

    /**
     * 保存角色。
     *
     * @param roleSaveDto 角色保存请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "角色信息新增", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "角色信息新增")
    @OptLogRecord(category = "角色信息", template = "新增角色「#{[name]}」")
    @PostMapping("/save")
    public Long saveRole(@Validated @RequestBody RoleSaveDTO roleSaveDto) {
        return roleService.save(roleSaveDto);
    }

    /**
     * 更新角色。
     *
     * @param roleUpdateDto 角色更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "角色信息修改", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "角色信息修改")
    @OptLogRecord(bizNo = "#p0.id", category = "角色信息", template = "修改角色「#{[name]}」")
    @PostMapping("/update")
    public Long updateRole(@Validated @RequestBody RoleUpdateDTO roleUpdateDto) {
        return roleService.updateById(roleUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "角色信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "角色信息删除")
    @OptLogRecord(bizNo = "#p0", category = "角色信息", template = "删除角色")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return roleService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "角色信息批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "角色信息批量删除")
    @OptLogRecord(category = "角色信息", template = "批量删除角色")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return roleService.deleteBatchByIds(deleteDto);
    }
}
