package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderConfigSecretService;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderConfigService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 社交供应商配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/social-provider-config")
@Api(tags = {"社交供应商配置管理"})
@RequiredArgsConstructor
public class SocialProviderConfigController {

    private final SocialProviderConfigService socialProviderConfigService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;
    private final SocialProviderConfigSecretService socialProviderConfigSecretService;

    /**
     * 社交提供方配置分页查询。
     *
     * @param current                 当前页
     * @param size                    每页数量
     * @param socialProviderConfigDto 社交提供方配置请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "社交供应商配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "社交供应商配置分页查询")
    @PostMapping("/page")
    public Page<SocialProviderConfigVO> socialProviderConfigPage(@RequestParam(value = "current") Integer current,
                                                                 @RequestParam(value = "size") Integer size,
                                                                 @RequestBody SocialProviderConfigDTO socialProviderConfigDto) {
        return socialProviderConfigService.page(new Page<>(current, size), socialProviderConfigDto);
    }

    /**
     * 查询社交提供方配置列表。
     *
     * @param socialProviderConfigDto 社交提供方配置请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "社交供应商配置列表查询", httpMethod = "POST", response = SocialProviderConfigVO.class)
    @HttpRequestLog(value = "社交供应商配置列表查询")
    @PostMapping("/list")
    public List<SocialProviderConfigVO> socialProviderConfigList(@RequestBody SocialProviderConfigDTO socialProviderConfigDto) {
        return socialProviderConfigService.list(socialProviderConfigDto);
    }

    /**
     * 获取社交提供方配置（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "社交供应商配置详情查询", httpMethod = "GET", response = SocialProviderConfigVO.class)
    @HttpRequestLog(value = "社交供应商配置详情查询")
    @GetMapping("/getById")
    public SocialProviderConfigVO getSocialProviderConfigById(@RequestParam(value = "id") Long id) {
        return socialProviderConfigService.getById(id);
    }

    /**
     * 保存社交提供方配置。
     *
     * @param socialProviderConfigSaveDto 社交提供方配置保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商配置新增")
    @OptLogRecord(bizNo = "#p0.configCode", category = "社交供应商配置", template = "新增社交供应商配置「#{[displayName]}」（编码：#{[configCode]}）")
    @PostMapping("/save")
    public Boolean saveSocialProviderConfig(@Validated @RequestBody SocialProviderConfigSaveDTO socialProviderConfigSaveDto) {
        return socialProviderConfigService.save(socialProviderConfigSaveDto);
    }

    /**
     * 更新社交提供方配置。
     *
     * @param socialProviderConfigUpdateDto 社交提供方配置更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商配置修改")
    @OptLogRecord(bizNo = "#p0.id", category = "社交供应商配置", template = "修改社交供应商配置「#{[displayName]}」（编码：#{[configCode]}）")
    @PostMapping("/update")
    public Boolean updateSocialProviderConfig(@Validated @RequestBody SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto) {
        return socialProviderConfigService.updateById(socialProviderConfigUpdateDto);
    }

    /**
     * 写入社交提供方配置密钥。
     *
     * @param id      主键ID
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "写入或轮换社交供应商客户端密钥", httpMethod = "POST", response = Boolean.class)
    @OptLogRecord(bizNo = "#p0", category = "社交供应商配置", template = "写入或轮换社交供应商客户端密钥")
    @PostMapping("/{id}/secret")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.SOCIAL_PROVIDER_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public Boolean writeSocialProviderConfigSecret(@PathVariable Long id,
                                                   @Validated @RequestBody SocialProviderConfigSecretWriteDTO request) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.SOCIAL_PROVIDER_CONFIG_WRITE, String.valueOf(id),
                Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> socialProviderConfigSecretService.writeClientSecret(id, request.getClientSecret()));
    }

    /**
     * 更新社交提供方配置状态。
     *
     * @param id      主键ID
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "启用或禁用社交供应商配置", httpMethod = "POST", response = Boolean.class)
    @OptLogRecord(bizNo = "#p0", category = "社交供应商配置", template = "启用或禁用社交供应商配置")
    @PostMapping("/{id}/status")
    public Boolean updateSocialProviderConfigStatus(@PathVariable Long id,
                                                    @Validated @RequestBody SocialProviderConfigStatusUpdateDTO request) {
        return socialProviderConfigService.updateStatus(id, request.getStatus());
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商配置删除")
    @OptLogRecord(bizNo = "#p0", category = "社交供应商配置", template = "删除社交供应商配置")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return socialProviderConfigService.deleteById(id);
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
        return socialProviderConfigService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param socialProviderConfigDto 社交供应商配置导出DTO
     * @param response                响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody SocialProviderConfigDTO socialProviderConfigDto, HttpServletResponse response) {
        socialProviderConfigService.exportData(socialProviderConfigDto, response);
    }

}
