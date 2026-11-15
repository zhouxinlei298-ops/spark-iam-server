package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.MyProfileUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserConsentVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SelfSsoSessionRevocationApplicationService;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserConsentQueryService;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 个人设置 前端控制器
 * </p>
 * <p>
 * 面向当前登录用户自身的资料维护，所有接口均从登录态解析用户身份，
 * 忽略前端传入的用户ID，避免越权修改他人信息。
 *
 * @author zhouxinlei
 * @since 2023-05-04 10:33:40
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/me")
@Api(tags = {"个人设置管理"})
@RequiredArgsConstructor
public class UserSettingController {

    private final UserService userService;
    private final UserConsentQueryService userConsentQueryService;
    private final ObjectProvider<UserAuthorizationConsentQuery> authorizationConsentQueryProvider;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final SelfSsoSessionRevocationApplicationService ssoSessionRevocationService;

    /**
     * 更新MyBasic信息。
     *
     * @param profileUpdateDto 资料更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "修改登录用户基础信息", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "登录用户基础信息修改")
    @PostMapping("/basic-info/update")
    public Long updateMyBasicInfo(@Validated @RequestBody MyProfileUpdateDTO profileUpdateDto) {
        // 自服务 DTO 不含 id/email/phone；这里继续从登录态解析当前用户，防止上下文伪造。
        return userService.updateMyProfile(authenticatedUserContext.requiredUserId(), profileUpdateDto);
    }

    /**
     * my同意。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询登录用户协议同意记录", httpMethod = "GET", response = UserConsentVO.class)
    @HttpRequestLog(value = "查询登录用户协议同意记录")
    @GetMapping("/consents")
    public List<UserConsentVO> myConsents() {
        return userConsentQueryService.listByTenantAndUser(authenticatedUserContext.requiredTenantId(),
                authenticatedUserContext.requiredUserId());
    }

    /**
     * my授权。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询登录用户已授权应用", httpMethod = "GET", response = UserAuthorizationConsentSnapshot.class)
    @HttpRequestLog(value = "查询登录用户已授权应用")
    @GetMapping("/authorizations")
    public List<UserAuthorizationConsentSnapshot> myAuthorizations() {
        return query().findByPrincipalAndTenant(authenticatedUserContext.requiredSubject(),
                authenticatedUserContext.requiredPrincipalName(), authenticatedUserContext.requiredTenantId());
    }

    /**
     * 撤销My授权。
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    @ApiOperation(value = "撤销登录用户应用授权", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "撤销登录用户应用授权")
    @DeleteMapping("/authorizations/revoke")
    public Boolean revokeMyAuthorization(@RequestParam("appId") String appId) {
        return query().revoke(authenticatedUserContext.requiredSubject(),
                authenticatedUserContext.requiredPrincipalName(), authenticatedUserContext.requiredTenantId(), appId);
    }

    /**
     * 撤销My授权。
     *
     * @param appIds 应用ID集合
     * @return 受影响行数
     */
    @ApiOperation(value = "批量撤销登录用户应用授权", httpMethod = "DELETE", response = Integer.class)
    @HttpRequestLog(value = "登录用户应用授权批量撤销")
    @DeleteMapping("/authorizations/revoke-batch")
    public Integer revokeMyAuthorizations(@RequestBody List<String> appIds) {
        ArgumentAssert.notEmpty(appIds, "请选择要撤销授权的应用");
        ArgumentAssert.isTrue(appIds.size() <= 50, "单次最多撤销50个应用授权");
        Set<String> uniqueAppIds = new LinkedHashSet<>(appIds);
        uniqueAppIds.forEach(appId -> ArgumentAssert.notEmpty(appId, "应用ID不能为空"));

        UserAuthorizationConsentQuery consentQuery = query();
        String subjectId = authenticatedUserContext.requiredSubject();
        String principalName = authenticatedUserContext.requiredPrincipalName();
        String tenantId = authenticatedUserContext.requiredTenantId();
        int revokedCount = 0;
        for (String appId : uniqueAppIds) {
            if (consentQuery.revoke(subjectId, principalName, tenantId, appId)) {
                revokedCount++;
            }
        }
        return revokedCount;
    }

    /**
     * 撤销AllMy授权。
     *
     * @return 受影响行数
     */
    @ApiOperation(value = "撤销登录用户全部应用授权", httpMethod = "DELETE", response = Integer.class)
    @HttpRequestLog(value = "登录用户全部应用授权撤销")
    @DeleteMapping("/authorizations/revoke-all")
    public Integer revokeAllMyAuthorizations() {
        return query().revokeAll(authenticatedUserContext.requiredSubject(),
                authenticatedUserContext.requiredPrincipalName(), authenticatedUserContext.requiredTenantId());
    }

    /**
     * 撤销AllMySSO会话。
     *
     * @return 受影响行数
     */
    @ApiOperation(value = "撤销登录用户登录租户下的全部SSO登录会话", httpMethod = "POST", response = Integer.class)
    @HttpRequestLog(value = "登录用户登录租户SSO会话撤销")
    @PostMapping("/sso-sessions/revoke-all")
    public Integer revokeAllMySsoSessions() {
        // 只撤销当前用户在登录租户下的 SSO 会话；BFF 应用会话、受信 MFA 设备与其他租户会话不受影响。
        return ssoSessionRevocationService.revokeAllCurrentTenantSessions();
    }

    private UserAuthorizationConsentQuery query() {
        UserAuthorizationConsentQuery query = authorizationConsentQueryProvider.getIfAvailable();
        ArgumentAssert.notNull(query, "授权管理能力未启用");
        return query;
    }

}
