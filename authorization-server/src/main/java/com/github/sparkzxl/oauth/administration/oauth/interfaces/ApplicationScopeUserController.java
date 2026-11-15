package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationScopeUserService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 应用授权准入名单 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application-scope-user")
@Api(tags = {"应用授权准入名单管理"})
@RequiredArgsConstructor
public class ApplicationScopeUserController {

    private final ApplicationScopeUserService applicationScopeUserService;

    /**
     * 应用作用域用户分页查询。
     *
     * @param current                 当前页
     * @param size                    每页数量
     * @param applicationScopeUserDto 应用作用域用户请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "应用授权准入名单分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "应用授权准入名单分页查询")
    @PostMapping("/page")
    public Page<ApplicationScopeUserVO> applicationScopeUserPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                                 @RequestBody ApplicationScopeUserDTO applicationScopeUserDto) {
        return applicationScopeUserService.page(new Page<>(current, size), applicationScopeUserDto);
    }

    /**
     * 查询应用作用域用户列表。
     *
     * @param applicationScopeUserDto 应用作用域用户请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "应用授权准入名单列表查询", httpMethod = "POST", response = ApplicationScopeUserVO.class)
    @HttpRequestLog(value = "应用授权准入名单列表查询")
    @PostMapping("/list")
    public List<ApplicationScopeUserVO> applicationScopeUserList(@RequestBody ApplicationScopeUserDTO applicationScopeUserDto) {
        return applicationScopeUserService.list(applicationScopeUserDto);
    }

    /**
     * 获取应用作用域用户（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用授权准入名单详情查询", httpMethod = "GET", response = ApplicationScopeUserVO.class)
    @HttpRequestLog(value = "应用授权准入名单详情查询")
    @GetMapping("/getById")
    public ApplicationScopeUserVO getApplicationScopeUserById(@RequestParam(value = "id") Long id) {
        return applicationScopeUserService.getById(id);
    }

    /**
     * 保存应用作用域用户。
     *
     * @param applicationScopeUserSaveDto 应用作用域用户保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "应用授权准入名单新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "应用授权准入名单新增")
    @PostMapping("/save")
    public Boolean saveApplicationScopeUser(@Validated @RequestBody ApplicationScopeUserSaveDTO applicationScopeUserSaveDto) {
        return applicationScopeUserService.save(applicationScopeUserSaveDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "应用授权准入名单删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "应用授权准入名单删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return applicationScopeUserService.deleteById(id);
    }

}
