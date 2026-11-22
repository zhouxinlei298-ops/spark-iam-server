package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapDefaultVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPreviewVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapTemplateManageVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import javax.validation.Valid;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapTemplateManageService;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoVO;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapPlanService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantInfoService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租户信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/tenant")
@Api(tags = {"租户信息管理"})
@RequiredArgsConstructor
public class TenantInfoController {

    private final TenantBootstrapTemplateManageService tenantBootstrapTemplateManageService;

    private final TenantInfoService tenantInfoService;

    private final TenantOssBootstrapProvisioner tenantOssBootstrapProvisioner;
    private final TenantBootstrapPlanService tenantBootstrapPlanService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 租户信息分页查询
     *
     * @param current       当前页
     * @param size          分页显示数量
     * @param tenantInfoDto 租户信息DTO分页查询对象
     * @return Page<TenantInfo>
     */
    @ApiOperation(value = "租户信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "租户信息分页查询")
    @PostMapping("/page")
    public Page<TenantInfoVO> tenantInfoPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                             @RequestBody TenantInfoDTO tenantInfoDto) {
        return tenantInfoService.page(new Page<>(current, size), tenantInfoDto);
    }


    /**
     * 租户信息列表查询
     *
     * @param tenantInfoDto 租户信息DTO列表查询对象
     * @return List<TenantInfoVO>
     */
    @ApiOperation(value = "租户信息列表查询", httpMethod = "POST", response = TenantInfoVO.class)
    @HttpRequestLog(value = "租户信息列表查询")
    @PostMapping("/list")
    public List<TenantInfoVO> tenantInfoList(@RequestBody TenantInfoDTO tenantInfoDto) {
        return tenantInfoService.list(tenantInfoDto);
    }

    /**
     * 租户信息详情查询
     *
     * @param id id
     * @return TenantInfoVO
     */
    @ApiOperation(value = "租户信息详情查询", httpMethod = "GET", response = TenantInfoVO.class)
    @HttpRequestLog(value = "租户信息详情查询")
    @GetMapping("/getById")
    public TenantInfoVO getTenantInfoById(@RequestParam(value = "id") Long id) {
        return tenantInfoService.getById(id);
    }

    /**
     * 租户信息详情查询
     *
     * @param tenantId id
     * @return TenantInfoVO
     */
    @ApiOperation(value = "根据租户id查询租户信息详情", httpMethod = "GET", response = TenantInfoVO.class)
    @HttpRequestLog(value = "根据租户id查询租户信息详情")
    @GetMapping("/getByTenantId")
    public TenantInfoVO getByTenantId(@RequestParam(value = "tenantId") String tenantId) {
        return tenantInfoService.getByTenantId(tenantId);
    }

    /**
     * 查询新租户初始化默认模板。
     *
     * @return 默认初始化模板
     */
    @ApiOperation(value = "新租户初始化默认模板查询", httpMethod = "GET", response = TenantBootstrapDefaultVO.class)
    @GetMapping("/bootstrap/default")
    public TenantBootstrapDefaultVO bootstrapDefault() {
        return tenantBootstrapPlanService.defaultPlan();
    }

    /**
     * 预览新租户初始化结果。
     *
     * @param tenantInfoSaveDTO 租户初始化参数
     * @return 初始化预览
     */
    @ApiOperation(value = "新租户初始化预览", httpMethod = "POST",
            response = TenantBootstrapPreviewVO.class)
    @PostMapping("/bootstrap/preview")
    public TenantBootstrapPreviewVO previewBootstrap(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Validated @RequestBody TenantInfoSaveDTO tenantInfoSaveDTO) {
        // 与 bootstrap 端点同契约：请求键只由 HTTP 边界注入（DTO 字段 @JsonIgnore），
        // 预览与提交共享同一键，保证派生的应用分支幂等键一致。
        tenantInfoSaveDTO.setRequestKey(RequestKeyDeriver.normalizeOptional(idempotencyKey));
        return tenantBootstrapPlanService.preview(tenantInfoSaveDTO);
    }

    /**
     * 聚合初始化新租户。
     *
     * @param response 写入新建租户标识的响应
     * @param idempotencyKey 创建请求幂等键
     * @param tenantInfoSaveDTO 租户初始化参数
     * @return Boolean
     */
    @ApiOperation(value = "新租户聚合初始化", httpMethod = "POST", response = Boolean.class)
    @ApiImplicitParam(name = "Idempotency-Key", value = "租户聚合创建请求键", required = true,
            paramType = "header", dataTypeClass = String.class)
    @OptLogRecord(bizNo = "#p2.tenantId", category = "租户信息", template = "新增租户「#{[name]}」（租户：#{[tenantId]}）")
    @PostMapping("/bootstrap")
    @SensitiveOperationGuarded("TENANT_BOOTSTRAP")
    @AdminPermission("platform:admin")
    public Boolean bootstrapTenant(
            javax.servlet.http.HttpServletResponse response,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Validated @RequestBody TenantInfoSaveDTO tenantInfoSaveDTO) {
        // 廉价校验前置：name 非空在证据消费前确认；租户唯一性等 DB 校验在服务内（消费后失败=重新验证，已记录）。
        ArgumentAssert.notBlank(tenantInfoSaveDTO.getName(), "租户名称不能为空");
        String requestKey = RequestKeyDeriver.normalizeOptional(idempotencyKey);
        ArgumentAssert.notEmpty(requestKey, "租户聚合初始化必须携带Idempotency-Key");
        tenantInfoSaveDTO.setRequestKey(requestKey);
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("tenantId", tenantInfoSaveDTO.getTenantId() == null ? "" : tenantInfoSaveDTO.getTenantId());
        params.put("name", tenantInfoSaveDTO.getName());
        params.put("requestKey", requestKey);
        String reference = java.util.Optional.ofNullable(tenantInfoSaveDTO.getTenantId())
                .filter(v -> !v.trim().isEmpty()).orElse(tenantInfoSaveDTO.getName());
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.TENANT_BOOTSTRAP, reference, params);
        Boolean created = sensitiveOperationGuard.executeAndReport(ticket,
                () -> tenantInfoService.bootstrap(tenantInfoSaveDTO));
        if (Boolean.TRUE.equals(created)) {
            response.setHeader("X-Created-Tenant-Id", tenantInfoSaveDTO.getTenantId());
        }
        return created;
    }

    /**
     * 查询新增租户可用的OSS初始化选项。
     *
     * @return 平台默认和可选择绑定
     */
    @ApiOperation(value = "新增租户OSS初始化选项查询", httpMethod = "GET",
            response = TenantOssBootstrapOptionsVO.class)
    @GetMapping("/bootstrap/oss-options")
    public TenantOssBootstrapOptionsVO ossBootstrapOptions() {
        return tenantOssBootstrapProvisioner.options();
    }


    /**
     * 租户信息修改
     *
     * @param tenantInfoUpdateDTO 租户信息修改DTO
     * @return boolean
     */
    @ApiOperation(value = "租户信息修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "租户信息修改")
    @OptLogRecord(bizNo = "#p0.id", category = "租户信息", template = "修改租户「#{[name]}」（租户：#{[tenantId]}）")
    @PostMapping("/update")
    public Boolean updateTenantInfo(@Validated @RequestBody TenantInfoUpdateDTO tenantInfoUpdateDTO) {
        return tenantInfoService.updateById(tenantInfoUpdateDTO);
    }

    /**
     * 租户信息删除
     *
     * @param id id
     * @return Boolean
     */
    @ApiOperation(value = "租户信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "租户信息删除")
    @OptLogRecord(bizNo = "#p0", category = "租户信息", template = "删除租户")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded("TENANT_DELETE")
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        // 廉价校验前置：存在性在证据消费前确认（服务内另有 master 禁删等校验，消费后失败将重新验证）。
        ArgumentAssert.notNull(tenantInfoService.getById(id), "租户信息不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.TENANT_DELETE, String.valueOf(id),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> tenantInfoService.deleteById(id));
    }


    /**
     * 查询当前激活的租户初始化模板（平台级配置）。
     *
     * @return 模板视图；未配置时返回内置标准模板占位
     * @author zhouxinlei
     * @since 2026-11-22
     */
    @ApiOperation(value = "查询租户初始化模板")
    @HttpRequestLog(value = "查询租户初始化模板")
    @AdminPermission("platform:admin")
    @GetMapping("/bootstrap-template")
    public TenantBootstrapTemplateManageVO getBootstrapTemplate() {
        return tenantBootstrapTemplateManageService.getActiveTemplate();
    }

    /**
     * 更新租户初始化模板：内容经引导契约校验后落库（版本递增），校验失败拒绝保存。
     *
     * @param updateDto 模板更新参数
     * @return 是否成功
     * @author zhouxinlei
     * @since 2026-11-22
     */
    @ApiOperation(value = "更新租户初始化模板")
    @HttpRequestLog(value = "更新租户初始化模板")
    @AdminPermission("platform:admin")
    @PutMapping("/bootstrap-template")
    public Boolean updateBootstrapTemplate(@Valid @RequestBody TenantBootstrapTemplateUpdateDTO updateDto) {
        return tenantBootstrapTemplateManageService.updateTemplate(updateDto);
    }
}

