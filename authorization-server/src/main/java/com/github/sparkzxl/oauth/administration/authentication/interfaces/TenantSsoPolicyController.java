package com.github.sparkzxl.oauth.administration.authentication.interfaces;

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
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantSsoPolicyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户SSO策略 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-sso-policy")
@Api(tags = {"租户SSO策略管理"})
@RequiredArgsConstructor
public class TenantSsoPolicyController {

    private final TenantSsoPolicyService tenantSsoPolicyService;

    /**
     * 租户SSO策略分页查询。
     *
     * @param current            当前页
     * @param size               每页数量
     * @param tenantSsoPolicyDto 租户SSO策略请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户SSO策略分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户SSO策略分页查询")
    @PostMapping("/page")
    public Page<TenantSsoPolicyVO> tenantSsoPolicyPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                       @RequestBody TenantSsoPolicyDTO tenantSsoPolicyDto) {
        return tenantSsoPolicyService.page(new Page<>(current, size), tenantSsoPolicyDto);
    }

    /**
     * 查询租户SSO策略列表。
     *
     * @param tenantSsoPolicyDto 租户SSO策略请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "租户SSO策略列表查询", httpMethod = "POST", response = TenantSsoPolicyVO.class)
    @HttpRequestLog(value = "租户SSO策略列表查询")
    @PostMapping("/list")
    public List<TenantSsoPolicyVO> tenantSsoPolicyList(@RequestBody TenantSsoPolicyDTO tenantSsoPolicyDto) {
        return tenantSsoPolicyService.list(tenantSsoPolicyDto);
    }

    /**
     * 获取租户SSO策略（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "租户SSO策略详情查询", httpMethod = "GET", response = TenantSsoPolicyVO.class)
    @HttpRequestLog(value = "租户SSO策略详情查询")
    @GetMapping("/getById")
    public TenantSsoPolicyVO getTenantSsoPolicyById(@RequestParam(value = "id") Long id) {
        return tenantSsoPolicyService.getById(id);
    }

    /**
     * 保存租户SSO策略。
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户SSO策略新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户SSO策略新增")
    @PostMapping("/save")
    public Boolean saveTenantSsoPolicy(@Validated @RequestBody TenantSsoPolicySaveDTO tenantSsoPolicySaveDto) {
        return tenantSsoPolicyService.save(tenantSsoPolicySaveDto);
    }

    /**
     * 更新租户SSO策略。
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户SSO策略修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户SSO策略修改")
    @PostMapping("/update")
    public Boolean updateTenantSsoPolicy(@Validated @RequestBody TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto) {
        return tenantSsoPolicyService.updateById(tenantSsoPolicyUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "租户SSO策略删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "租户SSO策略删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return tenantSsoPolicyService.deleteById(id);
    }
}
