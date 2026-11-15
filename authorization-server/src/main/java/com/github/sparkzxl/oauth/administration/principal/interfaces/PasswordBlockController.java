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
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PasswordBlockService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码拦截 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/password-block")
@Api(tags = {"密码拦截管理"})
@RequiredArgsConstructor
public class PasswordBlockController {

    private final PasswordBlockService passwordBlockService;

    /**
     * 密码阻断分页查询。
     *
     * @param current          当前页
     * @param size             每页数量
     * @param passwordBlockDto 密码阻断请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "密码拦截分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "密码拦截分页查询")
    @PostMapping("/page")
    public Page<PasswordBlockVO> passwordBlockPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                   @RequestBody PasswordBlockDTO passwordBlockDto) {
        return passwordBlockService.page(new Page<>(current, size), passwordBlockDto);
    }

    /**
     * 查询密码阻断列表。
     *
     * @param passwordBlockDto 密码阻断请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "密码拦截列表查询", httpMethod = "POST", response = PasswordBlockVO.class)
    @HttpRequestLog(value = "密码拦截列表查询")
    @PostMapping("/list")
    public List<PasswordBlockVO> passwordBlockList(@RequestBody PasswordBlockDTO passwordBlockDto) {
        return passwordBlockService.list(passwordBlockDto);
    }

    /**
     * 获取密码阻断（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "密码拦截详情查询", httpMethod = "GET", response = PasswordBlockVO.class)
    @HttpRequestLog(value = "密码拦截详情查询")
    @GetMapping("/getById")
    public PasswordBlockVO getPasswordBlockById(@RequestParam(value = "id") Long id) {
        return passwordBlockService.getById(id);
    }

    /**
     * 保存密码阻断。
     *
     * @param passwordBlockSaveDto 密码阻断保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "密码拦截新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "密码拦截新增")
    @PostMapping("/save")
    public Boolean savePasswordBlock(@Validated @RequestBody PasswordBlockSaveDTO passwordBlockSaveDto) {
        return passwordBlockService.save(passwordBlockSaveDto);
    }

    /**
     * 更新密码阻断。
     *
     * @param passwordBlockUpdateDto 密码阻断更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "密码拦截修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "密码拦截修改")
    @PostMapping("/update")
    public Boolean updatePasswordBlock(@Validated @RequestBody PasswordBlockUpdateDTO passwordBlockUpdateDto) {
        return passwordBlockService.updateById(passwordBlockUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "密码拦截删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "密码拦截删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return passwordBlockService.deleteById(id);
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
        return passwordBlockService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param passwordBlockDto 密码拦截导出DTO
     * @param response         响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody PasswordBlockDTO passwordBlockDto, HttpServletResponse response) {
        passwordBlockService.exportData(passwordBlockDto, response);
    }

}
