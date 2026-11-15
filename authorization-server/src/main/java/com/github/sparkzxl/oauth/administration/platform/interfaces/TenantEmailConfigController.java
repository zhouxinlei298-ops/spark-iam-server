package com.github.sparkzxl.oauth.administration.platform.interfaces;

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
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantEmailConfigService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户邮件配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-email-config")
@Api(tags = {"租户邮件配置管理"})
@RequiredArgsConstructor
public class TenantEmailConfigController {

    private final TenantEmailConfigService tenantEmailConfigService;

    /**
     * 租户邮箱配置分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param tenantEmailConfigDto 租户邮箱配置请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户邮件配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户邮件配置分页查询")
    @PostMapping("/page")
    public Page<TenantEmailConfigVO> tenantEmailConfigPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody TenantEmailConfigDTO tenantEmailConfigDto) {
        return tenantEmailConfigService.page(new Page<>(current, size), tenantEmailConfigDto);
    }

    /**
     * 查询租户邮箱配置列表。
     *
     * @param tenantEmailConfigDto 租户邮箱配置请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "租户邮件配置列表查询", httpMethod = "POST", response = TenantEmailConfigVO.class)
    @HttpRequestLog(value = "租户邮件配置列表查询")
    @PostMapping("/list")
    public List<TenantEmailConfigVO> tenantEmailConfigList(@RequestBody TenantEmailConfigDTO tenantEmailConfigDto) {
        return tenantEmailConfigService.list(tenantEmailConfigDto);
    }

    /**
     * 获取租户邮箱配置（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "租户邮件配置详情查询", httpMethod = "GET", response = TenantEmailConfigVO.class)
    @HttpRequestLog(value = "租户邮件配置详情查询")
    @GetMapping("/getById")
    public TenantEmailConfigVO getTenantEmailConfigById(@RequestParam(value = "id") Long id) {
        return tenantEmailConfigService.getById(id);
    }

    /**
     * 保存租户邮箱配置。
     *
     * @param tenantEmailConfigSaveDto 租户邮箱配置保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户邮件配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户邮件配置新增")
    @PostMapping("/save")
    public Boolean saveTenantEmailConfig(@Validated @RequestBody TenantEmailConfigSaveDTO tenantEmailConfigSaveDto) {
        return tenantEmailConfigService.save(tenantEmailConfigSaveDto);
    }

    /**
     * 更新租户邮箱配置。
     *
     * @param tenantEmailConfigUpdateDto 租户邮箱配置更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户邮件配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户邮件配置修改")
    @PostMapping("/update")
    public Boolean updateTenantEmailConfig(@Validated @RequestBody TenantEmailConfigUpdateDTO tenantEmailConfigUpdateDto) {
        return tenantEmailConfigService.updateById(tenantEmailConfigUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "租户邮件配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "租户邮件配置删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return tenantEmailConfigService.deleteById(id);
    }
}
