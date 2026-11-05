package org.apollo.oauth.administration.principal.interfaces;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.principal.application.model.SocialUserBindingVO;
import org.apollo.oauth.administration.principal.application.service.SocialUserBindingAdminService;
import org.apollo.oauth.administration.principal.application.service.SocialUserBindingQueryService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前用户社交绑定自服务接口。
 *
 * <p>只展示当前租户内属于当前用户的有效绑定；解绑 ID 不接受用户 ID 参数，
 * 服务端通过可信上下文校验绑定归属，并复用剩余登录方式保护与审计。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ResponseResult
@RestController
@RequestMapping({"/me/social-bindings", "/admin/personal/social-bindings"})
@Api(tags = {"当前用户社交绑定"})
@RequiredArgsConstructor
public class MySocialBindingController {

    private final ObjectProvider<SocialUserBindingQueryService> socialUserBindingQueryServiceProvider;
    private final ObjectProvider<SocialUserBindingAdminService> socialUserBindingAdminServiceProvider;

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询当前用户社交绑定", httpMethod = "GET", response = SocialUserBindingVO.class)
    @HttpRequestLog(value = "查询当前用户社交绑定")
    @GetMapping
    public List<SocialUserBindingVO> list() {
        return queryService().listActiveForCurrentUser();
    }

    /**
     * 解绑。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "解绑当前用户社交身份", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "解绑当前用户社交身份")
    @DeleteMapping("/{id}")
    public Boolean unbind(@PathVariable Long id) {
        adminService().unbindOwnById(id);
        return Boolean.TRUE;
    }

    private SocialUserBindingQueryService queryService() {
        SocialUserBindingQueryService service = socialUserBindingQueryServiceProvider.getIfAvailable();
        ArgumentAssert.notNull(service, "社交绑定能力未启用");
        return service;
    }

    private SocialUserBindingAdminService adminService() {
        SocialUserBindingAdminService service = socialUserBindingAdminServiceProvider.getIfAvailable();
        ArgumentAssert.notNull(service, "社交绑定能力未启用");
        return service;
    }

}
