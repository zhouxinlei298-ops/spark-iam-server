package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationEndpointVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationEndpointService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 应用端点信息 前端控制器（只读展示）
 * </p>
 * <p>
 * 端点信息由部署可信域与 SparkIAM web settings 派生，没有独立持久化状态，因此只保留按应用查询；
 * 原分页/列表/按 ID 查询没有页面消费方，随派生化一并退役。
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/endpoint")
@Api(tags = {"应用端点信息管理"})
@RequiredArgsConstructor
public class ApplicationEndpointController {

    private final ApplicationEndpointService applicationEndpointService;

    /**
     * 获取应用端点（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果对象
     */
    @ApiOperation(value = "应用ID查询应用端点信息", httpMethod = "GET", response = ApplicationEndpointVO.class)
    @HttpRequestLog(value = "应用ID查询应用端点信息")
    @GetMapping("/getByAppId")
    public ApplicationEndpointVO getApplicationEndpointByAppId(@RequestParam(value = "appId") String appId) {
        return applicationEndpointService.getByAppId(appId);
    }
}
