package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.MyLoginLogVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.LoginLogService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前用户登录记录自服务接口。
 *
 * <p>不接收用户ID参数；服务端固定使用登录态主体和租户过滤，避免个人页读出同租户他人记录。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ResponseResult
@RestController
@RequestMapping("/me/login-logs")
@Api(tags = {"当前用户登录记录"})
@RequiredArgsConstructor
public class MyLoginLogController {

    private final LoginLogService loginLogService;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * 分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询当前用户登录记录", httpMethod = "GET", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10")
    })
    @HttpRequestLog(value = "分页查询当前用户登录记录")
    @GetMapping
    public Page<MyLoginLogVO> page(@RequestParam("current") Integer current,
                                   @RequestParam("size") Integer size) {
        return loginLogService.pageByTenantAndUser(authenticatedUserContext.requiredTenantId(),
                authenticatedUserContext.requiredUserId(), current, size);
    }

    /**
     * 最新。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询当前用户最新登录记录", httpMethod = "GET", response = MyLoginLogVO.class)
    @HttpRequestLog(value = "查询当前用户最新登录记录")
    @GetMapping("/latest")
    public List<MyLoginLogVO> latest() {
        return loginLogService.lastLoginLogList();
    }
}
