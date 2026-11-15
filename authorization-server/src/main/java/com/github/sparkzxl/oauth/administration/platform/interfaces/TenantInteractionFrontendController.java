package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.InteractionFrontendVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantInteractionFrontendSaveCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantInteractionFrontendVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantInteractionFrontendApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 租户交互页前端绑定平台管理接口。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-interaction-frontends")
@Api(tags = {"租户交互页前端绑定"})
public class TenantInteractionFrontendController {

    private final TenantInteractionFrontendApplicationService applicationService;

    /**
     * 创建接口。
     *
     * @param applicationService 应用服务
     */
    public TenantInteractionFrontendController(TenantInteractionFrontendApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /**
     * 查询部署级前端登记表。
     *
     * @return 登记项
     */
    @ApiOperation(value = "交互页前端登记表查询", httpMethod = "GET", response = List.class)
    @GetMapping("/registry")
    public List<InteractionFrontendVO> registry() {
        return applicationService.registry();
    }

    /**
     * 查询租户绑定详情。
     *
     * @param tenantId 租户 ID
     * @return 绑定详情
     */
    @ApiOperation(value = "租户交互页前端绑定详情查询", httpMethod = "GET",
            response = TenantInteractionFrontendVO.class)
    @GetMapping("/detail")
    public TenantInteractionFrontendVO detail(@RequestParam("tenantId") String tenantId) {
        return applicationService.detail(tenantId);
    }

    /**
     * 保存租户绑定。
     *
     * @param command 保存命令
     * @return 保存成功返回 true
     */
    @ApiOperation(value = "租户交互页前端绑定保存", httpMethod = "POST")
    @HttpRequestLog(value = "租户交互页前端绑定保存")
    @PostMapping("/save")
    public Boolean save(@Validated @RequestBody TenantInteractionFrontendSaveCommand command) {
        return applicationService.save(command);
    }
}
