package org.apollo.oauth.administration.organization.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeVO;
import org.apollo.oauth.administration.organization.application.service.OrganizationScopeService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 组织范围 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/organization-scope")
@Api(tags = {"组织范围管理"})
@RequiredArgsConstructor
public class OrganizationScopeController {

    private final OrganizationScopeService organizationScopeService;

    /**
     * 组织作用域分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param organizationScopeDto 组织作用域请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "组织范围分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "组织范围分页查询")
    @PostMapping("/page")
    public Page<OrganizationScopeVO> organizationScopePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody OrganizationScopeDTO organizationScopeDto) {
        return organizationScopeService.page(new Page<>(current, size), organizationScopeDto);
    }

    /**
     * 查询组织作用域列表。
     *
     * @param organizationScopeDto 组织作用域请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "组织范围列表查询", httpMethod = "POST", response = OrganizationScopeVO.class)
    @HttpRequestLog(value = "组织范围列表查询")
    @PostMapping("/list")
    public List<OrganizationScopeVO> organizationScopeList(@RequestBody OrganizationScopeDTO organizationScopeDto) {
        return organizationScopeService.list(organizationScopeDto);
    }

    /**
     * 保存组织作用域。
     *
     * @param organizationScopeSaveDto 组织作用域保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "组织范围新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "组织范围新增")
    @PostMapping("/save")
    public Boolean saveOrganizationScope(@Validated @RequestBody OrganizationScopeSaveDTO organizationScopeSaveDto) {
        return organizationScopeService.save(organizationScopeSaveDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "组织范围删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "组织范围删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return organizationScopeService.deleteById(id);
    }

}
