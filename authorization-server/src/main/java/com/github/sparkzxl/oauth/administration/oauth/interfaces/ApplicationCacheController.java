package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import javax.annotation.Resource;
import javax.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationCacheDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationCacheVO;
import com.github.sparkzxl.oauth.administration.shared.application.service.ApplicationCacheService;
import org.springframework.web.bind.annotation.*;

/**
 * 缓存接口管理
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:20:23
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application-cache")
@Valid
@Api(tags = {"缓存接口管理"})
public class ApplicationCacheController {

    @Resource
    private ApplicationCacheService applicationCacheService;

    /**
     * 查询键分页。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param applicationCacheDto 应用缓存请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "查询缓存key分页列表")
    @HttpRequestLog(value = "查询缓存key分页列表")
    @PostMapping("/page")
    public Page<ApplicationCacheVO> findKeyPage(@RequestParam(value = "current") Integer current,
                                                @RequestParam(value = "size") Integer size,
                                                @RequestBody ApplicationCacheDTO applicationCacheDto) {
        return applicationCacheService.findKeyPage(current, size, applicationCacheDto.getKey(), applicationCacheDto.getType());
    }

    /**
     * del键。
     *
     * @param key 键参数
     * @return 是否成功
     */
    @ApiOperation(value = "删除缓存key")
    @HttpRequestLog(value = "删除缓存key")
    @DeleteMapping("/delKey")
    public boolean delKey(@RequestParam(value = "key") String key) {
        return applicationCacheService.delKey(key);
    }

    /**
     * 清理键。
     *
     * @param key 键参数
     * @return 受影响行数
     */
    @ApiOperation(value = "按缓存key模糊清理缓存")
    @HttpRequestLog(value = "按缓存key模糊清理缓存")
    @DeleteMapping("/clearByKey")
    public long clearByKey(@RequestParam(value = "key") String key) {
        return applicationCacheService.clearByKey(key);
    }
}
