package com.github.sparkzxl.oauth.administration.oauth.interfaces;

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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.io.IOException;
import javax.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.FileCopyUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 应用 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application")
@Api(tags = {"应用管理"})
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;
    private final ApplicationClientSecretService applicationClientSecretService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 应用分页查询。
     *
     * @param current        当前页
     * @param size           每页数量
     * @param applicationDto 应用请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用分页查询")
    @PostMapping("/page")
    public Page<ApplicationVO> applicationPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                               @RequestBody ApplicationDTO applicationDto) {
        return applicationService.page(new Page<>(current, size), applicationDto);
    }

    /**
     * 查询应用列表。
     *
     * @param applicationDto 应用请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用列表查询", httpMethod = "POST", response = ApplicationVO.class)
    @HttpRequestLog(value = "应用列表查询")
    @PostMapping("/list")
    public List<ApplicationVO> applicationList(@RequestBody ApplicationDTO applicationDto) {
        return applicationService.list(applicationDto);
    }

    /**
     * 获取应用（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用详情查询", httpMethod = "GET", response = ApplicationVO.class)
    @HttpRequestLog(value = "应用详情查询")
    @GetMapping("/getById")
    public ApplicationVO getApplicationById(@RequestParam(value = "id") Long id) {
        return applicationService.getById(id);
    }

    /**
     * 获取应用（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用ID查询应用详情", httpMethod = "GET", response = ApplicationVO.class)
    @HttpRequestLog(value = "应用ID查询应用详情")
    @GetMapping("/getByAppId")
    public ApplicationVO getApplicationByAppId(@RequestParam(value = "appId") String appId) {
        return applicationService.getByAppId(appId);
    }

    /**
     * 下载应用当前有效客户端密钥文件（附件流，不进接口 JSON；ADR-0018）。
     *
     * <p>文件名 {@code client-secret-<appId>.txt}，正文固定两行 {@code appId} 与 {@code clientSecret}，
     * 内容是读时门控通过的当前有效密钥。全部业务校验在写出附件前完成，校验失败仍走统一 JSON 错误信封，
     * 前端据此提示而不是落下一个空文件。</p>
     *
     * <p>本端点不开启 {@code @HttpRequestLog}：响应体是密钥明文，不得进入请求日志
     * （与社交供应商 secret 写入端点的 R-03 守卫同源）；附件响应带 {@code Cache-Control: no-store}。</p>
     *
     * <p>明文出口按平台管理员权限收敛（{@code @AdminPermission}），与同类的应用删除端点同级；
     * 内置客户端 {@code master} 的密钥由部署配置管理，服务层会拒绝为其签发下载（fail-closed）。</p>
     *
     * <p>映射上<b>不得</b>声明 {@code produces}：附件类型由方法内直接写入响应。一旦声明为二进制流，
     * 业务校验失败时异常处理器的 JSON 错误信封也受该声明约束而写不出来，最终被兜底成泛化的「请求失败」，
     * 前端拿不到「请轮换密钥后重新下载」的提示。</p>
     *
     * @param appId    应用ID
     * @param response 响应
     * @throws IOException 附件写出失败
     */
    @ApiOperation(value = "下载应用当前有效客户端密钥文件（附件流，不进接口 JSON）", httpMethod = "GET", response = void.class)
    @GetMapping("/downloadSecret")
    @AdminPermission("platform:admin")
    public void downloadSecret(@RequestParam("appId") String appId, HttpServletResponse response) throws IOException {
        ApplicationSecretDownloadResult result = applicationClientSecretService.downloadCurrentSecret(appId);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + result.getFileName());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentLengthLong(result.getContent().length);
        FileCopyUtils.copy(result.getContent(), response.getOutputStream());
    }

    /**
     * 保存应用。
     *
     * @param applicationSaveDto 应用保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用新增", httpMethod = "POST", response = Boolean.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "Idempotency-Key", value = "创建请求键；留空自动生成应用标识时必填",
                    required = false, paramType = "header", dataTypeClass = String.class)
    })
    @HttpRequestLog(value = "应用新增")
    @OptLogRecord(category = "应用", template = "新增应用「#{[appName]}」")
    @PostMapping("/save")
    public Boolean saveApplication(
            javax.servlet.http.HttpServletResponse response,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Validated @RequestBody ApplicationSaveDTO applicationSaveDto) {
        applicationSaveDto.setRequestKey(RequestKeyDeriver.normalizeOptional(idempotencyKey));
        Boolean saved = applicationService.save(applicationSaveDto);
        if (Boolean.TRUE.equals(saved)) {
            response.setHeader("X-Created-App-Id", applicationSaveDto.getAppId());
        }
        return saved;
    }

    /**
     * 更新应用。
     *
     * @param applicationUpdateDto 应用更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用修改")
    @OptLogRecord(bizNo = "#p0.id", category = "应用", template = "修改应用「#{[appName]}」")
    @PostMapping("/update")
    public Boolean updateApplication(@Validated @RequestBody ApplicationUpdateDTO applicationUpdateDto) {
        return applicationService.updateById(applicationUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用删除")
    @OptLogRecord(bizNo = "#p0", category = "应用", template = "删除应用")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded("APPLICATION_DELETE")
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        // 廉价校验前置（B10/T3）：先查应用并以 appId 作操作引用（051 §6），证据消费后再执行级联删除。
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO application =
                applicationService.getById(id);
        ArgumentAssert.notNull(application, "应用不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_DELETE, application.getAppId(),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationService.deleteById(id));
    }

}
