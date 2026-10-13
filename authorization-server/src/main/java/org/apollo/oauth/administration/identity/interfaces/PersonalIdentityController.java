package org.apollo.oauth.administration.identity.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.identity.application.model.PersonalInfo;
import org.apollo.oauth.administration.identity.application.service.PersonalIdentityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 个人身份自服务前端控制器。
 * </p>
 *
 * <p>只暴露"以登录态主体为准的身份查询"：该请求在
 * {@code SparkIamAdminBearerInterceptor} 中被显式判定为身份级请求，始终使用主体自身租户，
 * 不采用前端选择的租户上下文——BFF 会话初始化阶段尚无租户选择，正是依赖这一语义。
 * 响应体固定为裁剪后的 {@link PersonalInfo}：只含 BFF 会话装配需要的资料字段，掩盖码邮箱/手机号，
 * 不携带 RBAC、状态、职位、审计与扩展数据。
 * 其余个人中心操作由独立控制器承载，统一位于 {@code /admin/personal/**} 并使用登录租户。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
@ResponseResult
@RestController
@RequestMapping("/admin/personal")
@Api(tags = {"个人身份自服务"})
@RequiredArgsConstructor
public class PersonalIdentityController {

    private final PersonalIdentityService personalIdentityService;

    /**
     * 信息。
     *
     * @return 处理结果
     */
    @ApiOperation(value = "查询当前登录用户身份信息", httpMethod = "GET", response = PersonalInfo.class)
    @HttpRequestLog(value = "查询当前登录用户身份信息")
    @GetMapping("/info")
    public PersonalInfo info() {
        return personalIdentityService.currentIdentity();
    }
}
