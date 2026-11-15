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
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderSecretAuditService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 社交供应商密钥审计 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/social-provider-secret-audit")
@Api(tags = {"社交供应商密钥审计管理"})
@RequiredArgsConstructor
public class SocialProviderSecretAuditController {

    private final SocialProviderSecretAuditService socialProviderSecretAuditService;

    /**
     * 社交提供方密钥审计分页查询。
     *
     * @param current                      当前页
     * @param size                         每页数量
     * @param socialProviderSecretAuditDto 社交提供方密钥审计请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "社交供应商密钥审计分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "社交供应商密钥审计分页查询")
    @PostMapping("/page")
    public Page<SocialProviderSecretAuditVO> socialProviderSecretAuditPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                           @RequestBody SocialProviderSecretAuditDTO socialProviderSecretAuditDto) {
        return socialProviderSecretAuditService.page(new Page<>(current, size), socialProviderSecretAuditDto);
    }

    /**
     * 查询社交提供方密钥审计列表。
     *
     * @param socialProviderSecretAuditDto 社交提供方密钥审计请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "社交供应商密钥审计列表查询", httpMethod = "POST", response = SocialProviderSecretAuditVO.class)
    @HttpRequestLog(value = "社交供应商密钥审计列表查询")
    @PostMapping("/list")
    public List<SocialProviderSecretAuditVO> socialProviderSecretAuditList(@RequestBody SocialProviderSecretAuditDTO socialProviderSecretAuditDto) {
        return socialProviderSecretAuditService.list(socialProviderSecretAuditDto);
    }

    /**
     * 获取社交提供方密钥审计（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "社交供应商密钥审计详情查询", httpMethod = "GET", response = SocialProviderSecretAuditVO.class)
    @HttpRequestLog(value = "社交供应商密钥审计详情查询")
    @GetMapping("/getById")
    public SocialProviderSecretAuditVO getSocialProviderSecretAuditById(@RequestParam(value = "id") Long id) {
        return socialProviderSecretAuditService.getById(id);
    }

    /**
     * 保存社交提供方密钥审计。
     *
     * @param socialProviderSecretAuditSaveDto 社交提供方密钥审计保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商密钥审计新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商密钥审计新增")
    @PostMapping("/save")
    public Boolean saveSocialProviderSecretAudit(@Validated @RequestBody SocialProviderSecretAuditSaveDTO socialProviderSecretAuditSaveDto) {
        return socialProviderSecretAuditService.save(socialProviderSecretAuditSaveDto);
    }

    /**
     * 更新社交提供方密钥审计。
     *
     * @param socialProviderSecretAuditUpdateDto 社交提供方密钥审计更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商密钥审计修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商密钥审计修改")
    @PostMapping("/update")
    public Boolean updateSocialProviderSecretAudit(@Validated @RequestBody SocialProviderSecretAuditUpdateDTO socialProviderSecretAuditUpdateDto) {
        return socialProviderSecretAuditService.updateById(socialProviderSecretAuditUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商密钥审计删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商密钥审计删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return socialProviderSecretAuditService.deleteById(id);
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
        return socialProviderSecretAuditService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param socialProviderSecretAuditDto 社交供应商密钥审计导出DTO
     * @param response                     响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody SocialProviderSecretAuditDTO socialProviderSecretAuditDto, HttpServletResponse response) {
        socialProviderSecretAuditService.exportData(socialProviderSecretAuditDto, response);
    }

}
