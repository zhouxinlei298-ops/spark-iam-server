package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DatasourceConfigService;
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
 * 数据源配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/datasource-config")
@Api(tags = {"数据源配置管理"})
@RequiredArgsConstructor
public class DatasourceConfigController {

    private final DatasourceConfigService datasourceConfigService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 数据源配置分页查询。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param datasourceConfigDto 数据源配置请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "数据源配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "数据源配置分页查询")
    @PostMapping("/page")
    public Page<DatasourceConfigVO> datasourceConfigPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                         @RequestBody DatasourceConfigDTO datasourceConfigDto) {
        return datasourceConfigService.page(new Page<>(current, size), datasourceConfigDto);
    }

    /**
     * 查询数据源配置列表。
     *
     * @param datasourceConfigDto 数据源配置请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "数据源配置列表查询", httpMethod = "POST", response = DatasourceConfigVO.class)
    @HttpRequestLog(value = "数据源配置列表查询")
    @PostMapping("/list")
    public List<DatasourceConfigVO> datasourceConfigList(@RequestBody DatasourceConfigDTO datasourceConfigDto) {
        return datasourceConfigService.list(datasourceConfigDto);
    }

    /**
     * 获取数据源配置（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "数据源配置详情查询", httpMethod = "GET", response = DatasourceConfigVO.class)
    @HttpRequestLog(value = "数据源配置详情查询")
    @GetMapping("/getById")
    public DatasourceConfigVO getDatasourceConfigById(@RequestParam(value = "id") Long id) {
        return datasourceConfigService.getById(id);
    }

    /**
     * 保存数据源配置。
     *
     * @param datasourceConfigSaveDto 数据源配置保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "数据源配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "数据源配置新增")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveDatasourceConfig(@Validated @RequestBody DatasourceConfigSaveDTO datasourceConfigSaveDto) {
        // A-04：数据源写操作走 step-up（出站 JDBC 连接面）；证据按 code 绑定
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE, datasourceConfigSaveDto.getCode(),
                Collections.singletonMap("code", datasourceConfigSaveDto.getCode()));
        Boolean result;
        try {
            result = datasourceConfigService.save(datasourceConfigSaveDto);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
    }

    /**
     * 更新数据源配置。
     *
     * @param datasourceConfigUpdateDto 数据源配置更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "数据源配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "数据源配置修改")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateDatasourceConfig(@Validated @RequestBody DatasourceConfigUpdateDTO datasourceConfigUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE, datasourceConfigUpdateDto.getCode(),
                Collections.singletonMap("code", datasourceConfigUpdateDto.getCode()));
        Boolean result;
        try {
            result = datasourceConfigService.updateById(datasourceConfigUpdateDto);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "数据源配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "数据源配置删除")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        // delete 无业务编码，以 id 字符串作为操作引用（证据绑定键语义一致）
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.DATASOURCE_CONFIG_WRITE, String.valueOf(id),
                Collections.singletonMap("code", String.valueOf(id)));
        Boolean result;
        try {
            result = datasourceConfigService.deleteById(id);
        } catch (RuntimeException exception) {
            sensitiveOperationGuard.reportExecution(ticket, false);
            throw exception;
        }
        sensitiveOperationGuard.reportExecution(ticket, Boolean.TRUE.equals(result));
        return result;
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
        return datasourceConfigService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param datasourceConfigDto 数据源配置导出DTO
     * @param response            响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody DatasourceConfigDTO datasourceConfigDto, HttpServletResponse response) {
        datasourceConfigService.exportData(datasourceConfigDto, response);
    }

}
