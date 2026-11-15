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
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecuritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PasswordSecurityService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码安全配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/password-security")
@Api(tags = {"密码安全配置管理"})
@RequiredArgsConstructor
public class PasswordSecurityController {

    private final PasswordSecurityService passwordSecurityService;

    /**
     * 密码安全分页查询。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param passwordSecurityDto 密码安全请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "密码安全配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "密码安全配置分页查询")
    @PostMapping("/page")
    public Page<PasswordSecurityVO> passwordSecurityPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                         @RequestBody PasswordSecurityDTO passwordSecurityDto) {
        return passwordSecurityService.page(new Page<>(current, size), passwordSecurityDto);
    }

    /**
     * 查询密码安全列表。
     *
     * @param passwordSecurityDto 密码安全请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "密码安全配置列表查询", httpMethod = "POST", response = PasswordSecurityVO.class)
    @HttpRequestLog(value = "密码安全配置列表查询")
    @PostMapping("/list")
    public List<PasswordSecurityVO> passwordSecurityList(@RequestBody PasswordSecurityDTO passwordSecurityDto) {
        return passwordSecurityService.list(passwordSecurityDto);
    }

    /**
     * 获取密码安全（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "密码安全配置详情查询", httpMethod = "GET", response = PasswordSecurityVO.class)
    @HttpRequestLog(value = "密码安全配置详情查询")
    @GetMapping("/getById")
    public PasswordSecurityVO getPasswordSecurityById(@RequestParam(value = "id") Long id) {
        return passwordSecurityService.getById(id);
    }

    /**
     * 保存密码安全。
     *
     * @param passwordSecuritySaveDto 密码安全保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "密码安全配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "密码安全配置新增")
    @PostMapping("/save")
    public Boolean savePasswordSecurity(@Validated @RequestBody PasswordSecuritySaveDTO passwordSecuritySaveDto) {
        return passwordSecurityService.save(passwordSecuritySaveDto);
    }

    /**
     * 更新密码安全。
     *
     * @param passwordSecurityUpdateDto 密码安全更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "密码安全配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "密码安全配置修改")
    @PostMapping("/update")
    public Boolean updatePasswordSecurity(@Validated @RequestBody PasswordSecurityUpdateDTO passwordSecurityUpdateDto) {
        return passwordSecurityService.updateById(passwordSecurityUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "密码安全配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "密码安全配置删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return passwordSecurityService.deleteById(id);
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
        return passwordSecurityService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param passwordSecurityDto 密码安全配置导出DTO
     * @param response            响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody PasswordSecurityDTO passwordSecurityDto, HttpServletResponse response) {
        passwordSecurityService.exportData(passwordSecurityDto, response);
    }

}
