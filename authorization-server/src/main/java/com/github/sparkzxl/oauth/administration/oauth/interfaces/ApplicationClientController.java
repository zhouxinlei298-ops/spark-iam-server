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
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientService;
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
 * 应用客户端配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/client")
@Api(tags = {"应用客户端配置管理"})
@RequiredArgsConstructor
public class ApplicationClientController {

    private final ApplicationClientService applicationClientService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 应用客户端分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param applicationClientDto 应用客户端请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用客户端配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用客户端配置分页查询")
    @PostMapping("/page")
    public Page<ApplicationClientVO> applicationClientPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody ApplicationClientDTO applicationClientDto) {
        return applicationClientService.page(new Page<>(current, size), applicationClientDto);
    }

    /**
     * 查询应用客户端列表。
     *
     * @param applicationClientDto 应用客户端请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用客户端配置列表查询", httpMethod = "POST", response = ApplicationClientVO.class)
    @HttpRequestLog(value = "应用客户端配置列表查询")
    @PostMapping("/list")
    public List<ApplicationClientVO> applicationClientList(@RequestBody ApplicationClientDTO applicationClientDto) {
        return applicationClientService.list(applicationClientDto);
    }

    /**
     * 获取应用客户端（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用客户端配置详情查询", httpMethod = "GET", response = ApplicationClientVO.class)
    @HttpRequestLog(value = "应用客户端配置详情查询")
    @GetMapping("/getById")
    public ApplicationClientVO getApplicationClientById(@RequestParam(value = "id") Long id) {
        return applicationClientService.getById(id);
    }

    /**
     * 获取应用客户端（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用ID查询应用客户端配置", httpMethod = "GET", response = ApplicationClientVO.class)
    @HttpRequestLog(value = "应用ID查询应用客户端配置")
    @GetMapping("/getByAppId")
    public ApplicationClientVO getApplicationClientByAppId(@RequestParam(value = "appId") String appId) {
        return applicationClientService.getByAppId(appId);
    }

    /**
     * 保存应用客户端。
     *
     * @param applicationClientSaveDto 应用客户端保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端配置新增")
    @OptLogRecord(bizNo = "#p0.appId", category = "应用客户端配置", template = "新增应用客户端配置，所属应用「#{[appId]}」")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveApplicationClient(@Validated @RequestBody ApplicationClientSaveDTO applicationClientSaveDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(applicationClientSaveDto.getId() != null ? applicationClientSaveDto.getId() : applicationClientSaveDto.getAppId()),
                Collections.singletonMap("id", String.valueOf(applicationClientSaveDto.getId() != null ? applicationClientSaveDto.getId() : applicationClientSaveDto.getAppId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationClientService.save(applicationClientSaveDto));
    }

    /**
     * 更新应用客户端。
     *
     * @param applicationClientUpdateDto 应用客户端更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端配置修改")
    @OptLogRecord(bizNo = "#p0.id", category = "应用客户端配置", template = "修改应用客户端配置，所属应用「#{[appId]}」")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateApplicationClient(@Validated @RequestBody ApplicationClientUpdateDTO applicationClientUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.APPLICATION_CLIENT_WRITE, String.valueOf(applicationClientUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(applicationClientUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationClientService.updateById(applicationClientUpdateDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用客户端配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用客户端配置删除")
    @OptLogRecord(bizNo = "#p0", category = "应用客户端配置", template = "删除应用客户端配置")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationClientService.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @OptLogRecord(category = "应用客户端配置", template = "导入应用客户端配置")
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return applicationClientService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param applicationClientDto 应用客户端配置导出DTO
     * @param response             响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody ApplicationClientDTO applicationClientDto, HttpServletResponse response) {
        applicationClientService.exportData(applicationClientDto, response);
    }

}
