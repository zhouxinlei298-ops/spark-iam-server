package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageCapabilityView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageProfileView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageRevisionView;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPageApplicationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户认证页品牌配置管理 HTTP 接口
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@ResponseResult
@RestController
@RequestMapping("/admin/tenant")
public class TenantAuthPageProfileController {

    private final TenantAuthPageApplicationService applicationService;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * TenantAuthPageProfileController构造器。
     *
     * @param applicationService    应用服务参数
     * @param currentTenantProvider 当前租户提供方参数
     */
    public TenantAuthPageProfileController(TenantAuthPageApplicationService applicationService,
                                           CurrentTenantProvider currentTenantProvider) {
        this.applicationService = applicationService;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 查询当前配置能力
     *
     * @return Schema 与组件注册表能力
     */
    @GetMapping("/auth-page-schema")
    public AuthPageCapabilityView capabilities() {
        return applicationService.capabilities();
    }

    /**
     * 查询当前草稿与发布指针
     *
     * @return 管理端品牌配置
     */
    @GetMapping("/auth-page-profile")
    public TenantAuthPageProfileView current() {
        return applicationService.current(currentTenant());
    }

    /**
     * 预览。
     *
     * @param page 分页参数
     * @return 分页结果
     */
    @GetMapping("/auth-page-profile/preview/{page:login|consent|mfa|register|forgotPassword}")
    public AuthPageAppearanceView preview(@PathVariable String page) {
        return applicationService.preview(currentTenant(), page);
    }

    /**
     * 保存草稿
     *
     * @param draft 品牌配置
     * @return 保存后的管理视图
     */
    @PutMapping("/auth-page-profile")
    @HttpRequestLog("保存租户认证页品牌草稿")
    public TenantAuthPageProfileView saveDraft(@RequestBody JsonNode draft) {
        return applicationService.saveDraft(currentTenant(), draft);
    }

    /**
     * 发布当前草稿
     *
     * @return 新发布版本
     */
    @PostMapping("/auth-page-profile/publish")
    @HttpRequestLog("发布租户认证页品牌")
    public TenantAuthPageRevisionView publish() {
        return applicationService.publish(currentTenant());
    }

    /**
     * 重置。
     *
     * @return 分页结果
     */
    @PostMapping("/auth-page-profile/reset")
    @HttpRequestLog("重置并发布租户认证页品牌")
    public TenantAuthPageRevisionView reset() {
        return applicationService.resetAndPublish(currentTenant());
    }

    /**
     * 查询发布历史
     *
     * @return 发布历史
     */
    @GetMapping("/auth-page-profile/revisions")
    public List<TenantAuthPageRevisionView> revisions() {
        return applicationService.revisions(currentTenant());
    }

    /**
     * 回滚到历史版本
     *
     * @param version 历史版本
     * @return 回滚后的配置状态
     */
    @PostMapping("/auth-page-profile/revisions/{version}/rollback")
    @HttpRequestLog("回滚租户认证页品牌")
    public TenantAuthPageProfileView rollback(@PathVariable Integer version) {
        return applicationService.rollback(currentTenant(), version);
    }

    private String currentTenant() {
        String tenant = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenant)) {
            throw new SecurityException("缺少受信任租户上下文");
        }
        return tenant;
    }
}
