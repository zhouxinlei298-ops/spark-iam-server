package com.github.sparkzxl.oauth.administration.principal.interfaces;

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
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseVO;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.principal.application.service.EnterpriseService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业信息表 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/enterprise")
@Api(tags = {"企业信息表管理"})
@RequiredArgsConstructor
public class EnterpriseController {

    private final EnterpriseService enterpriseService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 企业分页查询。
     *
     * @param current       当前页
     * @param size          每页数量
     * @param enterpriseDto 企业请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "企业信息表分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "企业信息表分页查询")
    @PostMapping("/page")
    public Page<EnterpriseVO> enterprisePage(@RequestParam(value = "current") Integer current,
                                             @RequestParam(value = "size") Integer size,
                                             @RequestBody EnterpriseDTO enterpriseDto) {
        return enterpriseService.page(new Page<>(current, size), enterpriseDto);
    }

    /**
     * 查询企业列表。
     *
     * @param enterpriseDto 企业请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业信息表列表查询", httpMethod = "POST", response = EnterpriseVO.class)
    @HttpRequestLog(value = "企业信息表列表查询")
    @PostMapping("/list")
    public List<EnterpriseVO> enterpriseList(@RequestBody EnterpriseDTO enterpriseDto) {
        return enterpriseService.listForManagement(enterpriseDto);
    }

    /**
     * 查询企业用户列表。
     *
     * @param enterpriseDto 企业请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业用户列表查询", httpMethod = "POST", response = UserVO.class)
    @HttpRequestLog(value = "企业用户列表查询")
    @PostMapping("/user/list")
    public List<UserVO> enterpriseUserList(@RequestBody EnterpriseDTO enterpriseDto) {
        return enterpriseService.enterpriseUserList(enterpriseDto);
    }

    /**
     * 获取企业（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "企业信息表详情查询", httpMethod = "GET", response = EnterpriseVO.class)
    @HttpRequestLog(value = "企业信息表详情查询")
    @GetMapping("/getById")
    public EnterpriseVO getEnterpriseById(@RequestParam(value = "id") Long id) {
        return enterpriseService.getById(id);
    }

    /**
     * 保存企业。
     *
     * @param enterpriseSaveDto 企业保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业信息表新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业信息表新增")
    @PostMapping("/save")
    public Boolean saveEnterprise(@Validated @RequestBody EnterpriseSaveDTO enterpriseSaveDto) {
        return enterpriseService.save(enterpriseSaveDto);
    }

    /**
     * 更新企业。
     *
     * @param enterpriseUpdateDto 企业更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业信息表修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业信息表修改")
    @PostMapping("/update")
    public Boolean updateEnterprise(@Validated @RequestBody EnterpriseUpdateDTO enterpriseUpdateDto) {
        return enterpriseService.updateById(enterpriseUpdateDto);
    }

    /**
     * 企业缓存。
     *
     * @return 是否成功
     */
    @ApiOperation(value = "企业信息缓存", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业信息缓存")
    @PostMapping("/enterpriseCache")
    public Boolean enterpriseCache() {
        return enterpriseService.enterpriseCache();
    }

    /**
     * 企业信息表删除
     *
     * @param id id
     * @return Boolean
     */
    @ApiOperation(value = "企业信息表删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "企业信息表删除")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded("ENTERPRISE_DELETE")
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        // 廉价校验前置：存在性在证据消费前确认（数据保护清理等深校验消费后失败=重新验证，已记录）。
        ArgumentAssert.notNull(enterpriseService.getById(id), "企业不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.ENTERPRISE_DELETE, String.valueOf(id),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> enterpriseService.deleteById(id));
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "企业信息Excel导入", httpMethod = "POST", response = Integer.class)
    @HttpRequestLog(value = "企业信息Excel导入")
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return enterpriseService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param enterpriseDto 企业信息表导出DTO
     * @param response      响应参数
     */
    @ApiOperation(value = "企业信息Excel导出", httpMethod = "POST", response = Integer.class)
    @HttpRequestLog(value = "企业信息Excel导出")
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody EnterpriseDTO enterpriseDto, HttpServletResponse response) {
        enterpriseService.exportData(enterpriseDto, response);
    }


}
