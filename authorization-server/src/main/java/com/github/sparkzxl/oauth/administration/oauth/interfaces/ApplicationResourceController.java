package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationResourceService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 应用菜单资源 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/resource")
@Api(tags = {"应用菜单资源管理"})
@RequiredArgsConstructor
public class ApplicationResourceController {

    private final ApplicationResourceService applicationResourceService;

    /**
     * 获取应用资源。
     *
     * @param appId    应用ID
     * @param menuType 菜单类型参数
     * @return 结果对象
     */
    @ApiOperation(value = "查询应用菜单资源", httpMethod = "GET", response = ApplicationResourceVO.class)
    @HttpRequestLog(value = "查询应用菜单资源")
    @GetMapping("/getByAppId")
    public ApplicationResourceVO getApplicationResource(@RequestParam("appId") String appId,
                                                        @RequestParam(value = "menuType", required = false) String menuType) {
        return applicationResourceService.getApplicationResource(appId, menuType);
    }

    /**
     * 保存应用资源批量。
     *
     * @param applicationResourceSaveDto 应用资源保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "批量保存应用菜单资源", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "批量保存应用菜单资源")
    @PostMapping("/save/batch")
    public Boolean saveApplicationResourceBatch(@Validated @RequestBody ApplicationResourceSaveDTO applicationResourceSaveDto) {
        return applicationResourceService.saveApplicationResourceBatch(applicationResourceSaveDto);
    }

}
