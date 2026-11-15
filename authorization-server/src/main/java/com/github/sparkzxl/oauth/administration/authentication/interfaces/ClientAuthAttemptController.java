package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.ClientAuthAttemptService;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 应用范围内的认证尝试审计查询端点；审计记录不允许通过管理 API 修改。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ResponseResult
@RestController
@RequestMapping("/admin/application/client-auth-attempt")
@Api(tags = {"应用认证尝试审计"})
public class ClientAuthAttemptController {

    private final ClientAuthAttemptService clientAuthAttemptService;

    /**
     * ClientAuthAttemptController构造器。
     *
     * @param clientAuthAttemptService 客户端认证尝试服务参数
     */
    public ClientAuthAttemptController(ClientAuthAttemptService clientAuthAttemptService) {
        this.clientAuthAttemptService = clientAuthAttemptService;
    }

    /**
     * 分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param request 请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "认证尝试记录分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10")
    })
    @HttpRequestLog(value = "应用认证尝试审计查询")
    @PostMapping("/page")
    public Page<ClientAuthAttemptVO> page(@RequestParam("current") Integer current,
                                          @RequestParam("size") Integer size,
                                          @RequestBody ClientAuthAttemptDTO request) {
        return clientAuthAttemptService.page(new Page<ClientAuthAttempt>(current, size), request);
    }
}
