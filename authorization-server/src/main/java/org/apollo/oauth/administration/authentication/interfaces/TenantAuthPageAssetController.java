package org.apollo.oauth.administration.authentication.interfaces;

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
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetSaveDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetUpdateDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetVO;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPageAssetService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户认证页受控资产 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-auth-page-asset")
@Api(tags = {"租户认证页受控资产管理"})
@RequiredArgsConstructor
public class TenantAuthPageAssetController {

    private final TenantAuthPageAssetService tenantAuthPageAssetService;

    /**
     * 租户认证分页资源分页查询。
     *
     * @param current                当前页
     * @param size                   每页数量
     * @param tenantAuthPageAssetDto 租户认证分页资源请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户认证页受控资产分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户认证页受控资产分页查询")
    @PostMapping("/page")
    public Page<TenantAuthPageAssetVO> tenantAuthPageAssetPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                               @RequestBody TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        return tenantAuthPageAssetService.page(new Page<>(current, size), tenantAuthPageAssetDto);
    }

    /**
     * 查询租户认证分页资源列表。
     *
     * @param tenantAuthPageAssetDto 租户认证分页资源请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "租户认证页受控资产列表查询", httpMethod = "POST", response = TenantAuthPageAssetVO.class)
    @HttpRequestLog(value = "租户认证页受控资产列表查询")
    @PostMapping("/list")
    public List<TenantAuthPageAssetVO> tenantAuthPageAssetList(@RequestBody TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        return tenantAuthPageAssetService.list(tenantAuthPageAssetDto);
    }

    /**
     * 获取租户认证分页资源（按主键）。
     *
     * @param id 主键ID
     * @return 分页结果
     */
    @ApiOperation(value = "租户认证页受控资产详情查询", httpMethod = "GET", response = TenantAuthPageAssetVO.class)
    @HttpRequestLog(value = "租户认证页受控资产详情查询")
    @GetMapping("/getById")
    public TenantAuthPageAssetVO getTenantAuthPageAssetById(@RequestParam(value = "id") Long id) {
        return tenantAuthPageAssetService.getById(id);
    }

    /**
     * 保存租户认证分页资源。
     *
     * @param tenantAuthPageAssetSaveDto 租户认证分页资源保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户认证页受控资产新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户认证页受控资产新增")
    @PostMapping("/save")
    public Boolean saveTenantAuthPageAsset(@Validated @RequestBody TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto) {
        return tenantAuthPageAssetService.save(tenantAuthPageAssetSaveDto);
    }

    /**
     * 更新租户认证分页资源。
     *
     * @param tenantAuthPageAssetUpdateDto 租户认证分页资源更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "租户认证页受控资产修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户认证页受控资产修改")
    @PostMapping("/update")
    public Boolean updateTenantAuthPageAsset(@Validated @RequestBody TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto) {
        return tenantAuthPageAssetService.updateById(tenantAuthPageAssetUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "租户认证页受控资产删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "租户认证页受控资产删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return tenantAuthPageAssetService.deleteById(id);
    }
}
