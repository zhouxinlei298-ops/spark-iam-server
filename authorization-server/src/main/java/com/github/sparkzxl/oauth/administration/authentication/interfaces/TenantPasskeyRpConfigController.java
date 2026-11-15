package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigQueryDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigSaveCommand;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantPasskeyRpConfigApplicationService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 租户PasskeyRP配置平台管理 HTTP 接口
 * </p>
 * <p>
 * 仅平台管理员可读写（沿用 {@code /admin/platform/**} 的既有拦截约定）；接口层只做 HTTP 绑定，
 * 取值校验、可信域判定与 {@code rp_id} 保护由应用层完成。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@ResponseResult
@RestController
@RequestMapping("/admin/platform/passkey-rp-config")
@Api(tags = {"租户PasskeyRP配置"})
public class TenantPasskeyRpConfigController {

    private final TenantPasskeyRpConfigApplicationService applicationService;

    /**
     * 创建租户PasskeyRP配置 HTTP 接口
     *
     * @param applicationService 应用服务
     */
    public TenantPasskeyRpConfigController(TenantPasskeyRpConfigApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /**
     * 分页查询租户PasskeyRP配置
     *
     * @param current 当前页
     * @param size    分页大小
     * @param query   查询条件
     * @return 配置视图分页
     */
    @ApiOperation(value = "租户PasskeyRP配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户PasskeyRP配置分页查询")
    @PostMapping("/page")
    public Page<TenantPasskeyRpConfigVO> page(@RequestParam(value = "current") Integer current,
                                              @RequestParam(value = "size") Integer size,
                                              @RequestBody(required = false) TenantPasskeyRpConfigQueryDTO query) {
        return applicationService.page(new Page<>(current, size), query);
    }

    /**
     * 查询租户PasskeyRP配置详情
     *
     * @param tenantId 租户 ID
     * @return 配置视图
     */
    @ApiOperation(value = "租户PasskeyRP配置详情查询", httpMethod = "GET", response = TenantPasskeyRpConfigVO.class)
    @HttpRequestLog(value = "租户PasskeyRP配置详情查询")
    @GetMapping("/detail")
    public TenantPasskeyRpConfigVO detail(@RequestParam(value = "tenantId") String tenantId) {
        return applicationService.detail(tenantId);
    }

    /**
     * 保存租户PasskeyRP配置
     *
     * @param command 保存命令
     * @return 保存成功时返回 {@code true}
     */
    @ApiOperation(value = "租户PasskeyRP配置保存", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户PasskeyRP配置保存")
    @PostMapping("/save")
    public Boolean save(@Validated @RequestBody TenantPasskeyRpConfigSaveCommand command) {
        return applicationService.save(command);
    }
}
