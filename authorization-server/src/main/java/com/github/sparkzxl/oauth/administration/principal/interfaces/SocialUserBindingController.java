package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialUserBindingQueryDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialUserBindingVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingAdminService;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingQueryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * 社交用户绑定控制器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/social-user-bindings")
@Api(tags = {"标准社交绑定管理"})
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SocialUserBindingController {

    private final SocialUserBindingQueryService socialUserBindingQueryService;
    private final SocialUserBindingAdminService socialUserBindingAdminService;

    /**
     * 分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param query   查询参数
     * @return 分页结果
     */
    @ApiOperation(value = "标准社交绑定分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "标准社交绑定分页查询")
    @PostMapping("/page")
    public Page<SocialUserBindingVO> page(@RequestParam(value = "current") Integer current,
                                          @RequestParam(value = "size") Integer size,
                                          @RequestBody SocialUserBindingQueryDTO query) {
        return socialUserBindingQueryService.page(new Page<>(current, size),
                query.getProviderConfigId(), query.getBoundUserId(), query.getProviderCode(), query.getStatus(),
                query.getBoundFrom(), query.getBoundTo());
    }

    /**
     * 解绑。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "解绑标准社交身份", httpMethod = "DELETE")
    @HttpRequestLog(value = "解绑标准社交身份")
    @DeleteMapping("/{id}")
    public Boolean unbind(@PathVariable Long id) {
        socialUserBindingAdminService.unbindById(id);
        return Boolean.TRUE;
    }
}
