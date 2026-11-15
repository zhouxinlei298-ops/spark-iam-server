package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.SocialInteractionCallbackResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.SocialInteractionStateIndex;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloInteractionContextRunner;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResultVO;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.SsoSessionEffect;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionDenyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionSocialAuthorizeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.StrictAuthorizationInteractionDTO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Enumeration;
import java.util.Map;

/**
 * <p>
 * 授权交互 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18
 */
@Api(tags = "统一授权交互")
@Slf4j
@RestController
@RequestMapping("/oauth/interactions")
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class AuthorizationInteractionController {

    private final AuthorizationInteractionService interactionService;
    private final ApolloSocialInteractionService socialInteractionService;
    private final SocialInteractionStateIndex stateIndex;
    private final SsoSessionEffect ssoSessionEffect;
    private final AuthorizationInteractionProductResponseAdapter productResponseAdapter;
    private final ApolloInteractionContextRunner interactionContextRunner;
    /**
     * 交互完成回执存储；回执能力关闭时不装配，resume 行为与现状一致。
     */
    private final InteractionCompletionStore completionStore;

    /**
     * AuthorizationInteractionController构造器。
     *
     * @param interactionService               交互服务参数
     * @param socialInteractionServiceProvider 社交交互服务提供方参数
     * @param stateIndexProvider               stateIndex提供方参数
     * @param ssoSessionEffect                 SSO会话Effect参数
     * @param productResponseAdapter           product响应适配器参数
     * @param interactionContextRunner         交互上下文Runner参数
     * @param completionStoreProvider          交互完成回执存储提供方参数
     */
    public AuthorizationInteractionController(AuthorizationInteractionService interactionService,
                                              ObjectProvider<ApolloSocialInteractionService> socialInteractionServiceProvider,
                                              ObjectProvider<SocialInteractionStateIndex> stateIndexProvider,
                                              SsoSessionEffect ssoSessionEffect,
                                              AuthorizationInteractionProductResponseAdapter productResponseAdapter,
                                              ApolloInteractionContextRunner interactionContextRunner,
                                              ObjectProvider<InteractionCompletionStore> completionStoreProvider) {
        this.interactionService = interactionService;
        this.socialInteractionService = socialInteractionServiceProvider.getIfAvailable();
        this.stateIndex = stateIndexProvider.getIfAvailable();
        this.ssoSessionEffect = ssoSessionEffect;
        this.productResponseAdapter = productResponseAdapter;
        this.interactionContextRunner = interactionContextRunner;
        this.completionStore = completionStoreProvider.getIfAvailable();
    }

    /**
     * 获取交互。
     *Ò
     * @param interactionId 交互ID
     * @return 处理结果
     */
    @ApiOperation("读取受控登录交互展示信息")
    @HttpRequestLog("读取受控登录交互展示信息")
    @GetMapping("/{interactionId}")
    public ResponseEntity<?> getInteraction(@PathVariable String interactionId) throws IOException {
        return interactionContextRunner.runWithContext(interactionId,
                interaction -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(interactionService.getInteraction(interaction)));
    }

    /**
     * 转换为tp登记。
     *
     * @param interactionId 交互ID
     * @param csrfToken     csrf令牌参数
     * @return 处理结果
     */
    @ApiOperation("读取交互内 TOTP 绑定材料（首次绑定二维码）")
    @HttpRequestLog("读取交互内 TOTP 绑定材料（首次绑定二维码）")
    @GetMapping("/{interactionId}/totp/enrollment")
    public ResponseEntity<?> totpEnrollment(
            @PathVariable String interactionId,
            @RequestParam(name = AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN) String csrfToken)
            throws IOException {
        // 绑定材料含一次性 secret：不进入交互展示模型与挑战公开数据，只在本端点按需返回。
        return interactionContextRunner.runWithContext(interactionId, interaction -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(interactionService.totpEnrollment(interaction, csrfToken)));
    }

    /**
     * 恢复。
     *
     * @param request  请求参数
     * @param response 响应参数
     */
    @ApiOperation("统一恢复授权交互并提交")
    @HttpRequestLog("统一恢复授权交互并提交")
    @PostMapping("/resume")
    public void resume(@RequestBody AuthorizationInteractionResumeDTO request,
                       HttpServletResponse response) throws IOException {
        validateRequest(request);
        AuthorizationInteractionResumeResult result = interactionContextRunner.runWithContext(request.getInteractionId(),
                interaction -> {
                    AuthorizationInteractionResumeResult resumeResult = interactionService.resume(interaction, request);
                    // 只有授权交互真正结束（签发授权码或最终协议结果）才建立 SSO 会话；附加验证/同意
                    // 尚未完成时执行链会把已认证身份随挑战一起返回，此时建会话会让"验证失败/用户放弃"
                    // 留下已认证会话。缺口由下一次成功的交互恢复补齐。
                    if (!resumeResult.requiresUserInteraction()) {
                        recordCompletion(interaction, resumeResult);
                        ssoSessionEffect.applyCreate(response, resumeResult.authenticatedIdentity(),
                                resumeResult.factorEvidence(), resumeResult.rememberMeLifetime());
                    }
                    return resumeResult;
                });
        productResponseAdapter.write(response, result.response());
    }

    /**
     * 记录交互完成回执（通用协议侧能力，默认关闭）。
     *
     * <p>回执只含主体、租户与客户端稳定标识，供部署内可信网关查询；写入失败不阻断登录主流程。</p>
     *
     * @param interaction 交互上下文
     * @param result      完成结果
     */
    private void recordCompletion(AuthorizationInteractionContext interaction,
                                  AuthorizationInteractionResumeResult result) {
        if (completionStore == null || result.authenticatedIdentity() == null
                || result.authenticatedIdentity().getPrincipal() == null) {
            return;
        }
        try {
            completionStore.record(new InteractionCompletion(
                    interaction.interactionId(),
                    result.authenticatedIdentity().getPrincipal().getSubject(),
                    result.authenticatedIdentity().getPrincipal().getTenantId(),
                    interaction.originalRequest() == null ? null : interaction.originalRequest().clientId()));
        } catch (RuntimeException exception) {
            log.warn("Interaction completion record failed; gateway policy fallback stays fail-closed", exception);
        }
    }

    /**
     * 拒绝。
     *
     * @param request  请求参数
     * @param response 响应参数
     */
    @ApiOperation("拒绝服务端保存的授权请求")
    @HttpRequestLog("拒绝服务端保存的授权请求")
    @PostMapping("/deny")
    public void deny(@RequestBody AuthorizationInteractionDenyDTO request,
                     HttpServletResponse response) throws IOException {
        validateRequest(request);
        interactionContextRunner.runWithContext(request.getInteractionId(), interaction -> {
            productResponseAdapter.write(response, interactionService.deny(interaction, request));
            return null;
        });
    }

    /**
     * 社交Authorize。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation("开始服务端社交登录")
    @HttpRequestLog("开始服务端社交登录")
    @PostMapping("/social/authorize")
    public ResponseEntity<?> socialAuthorize(@RequestBody AuthorizationInteractionSocialAuthorizeDTO request)
            throws IOException {
        validateRequest(request);
        String location = interactionContextRunner.run(request.getInteractionId(),
                () -> requireSocialInteractionService().authorize(request));
        return ResponseEntity.ok(new AuthorizationInteractionResultVO().setLocation(location));
    }

    /**
     * 社交回调。
     *
     * @param state            state参数
     * @param code             编码参数
     * @param error            错误参数
     * @param errorDescription 错误Description参数
     * @param servletRequest   servlet请求参数
     * @param servletResponse  servlet响应参数
     */
    @ApiOperation("处理服务端社交登录回调")
    @HttpRequestLog("处理服务端社交登录回调")
    @GetMapping("/social/callback")
    public void socialCallback(
            @RequestParam(name = OAuth2ParameterNames.STATE) String state,
            @RequestParam(name = OAuth2ParameterNames.CODE, required = false) String code,
            @RequestParam(name = OAuth2ParameterNames.ERROR, required = false) String error,
            @RequestParam(name = OAuth2ParameterNames.ERROR_DESCRIPTION, required = false)
            String errorDescription,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) throws IOException {
        String interactionId = requireStateIndex().consume(state)
                .orElseThrow(AuthorizationInteractionException::invalidRequest);
        Map<String, String> additionalParameters = additionalParameters(servletRequest);
        SocialInteractionCallbackResult result = interactionContextRunner.run(interactionId, () -> {
            SocialInteractionCallbackResult callbackResult = requireSocialInteractionService()
                    .callback(interactionId, state, code, error, errorDescription, additionalParameters);
            ssoSessionEffect.applyCreate(servletResponse, callbackResult.authenticatedIdentity());
            return callbackResult;
        });
        productResponseAdapter.writeBrowserRedirect(servletResponse, result.location());
    }

    private Map<String, String> additionalParameters(HttpServletRequest servletRequest) {
        Map<String, String> additionalParameters = new java.util.LinkedHashMap<>();
        Enumeration<String> names = servletRequest.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (!OAuth2ParameterNames.STATE.equals(name) && !OAuth2ParameterNames.CODE.equals(name)
                    && !OAuth2ParameterNames.ERROR.equals(name)
                    && !OAuth2ParameterNames.ERROR_DESCRIPTION.equals(name)) {
                additionalParameters.put(name, servletRequest.getParameter(name));
            }
        }
        return additionalParameters;
    }

    private void validateRequest(StrictAuthorizationInteractionDTO request) {
        if (request == null || request.hasUnexpectedFields()) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "Invalid authorization interaction request");
        }
    }

    private ApolloSocialInteractionService requireSocialInteractionService() {
        if (socialInteractionService == null) {
            throw AuthorizationInteractionException.capabilityNotFound();
        }
        return socialInteractionService;
    }

    /**
     * 获取社交 state 索引
     *
     * @return 社交 state 索引
     */
    private com.github.sparkzxl.oauth.iam.authorization.domain.repository.SocialInteractionStateIndex
    requireStateIndex() {
        if (stateIndex == null) {
            throw AuthorizationInteractionException.capabilityNotFound();
        }
        return stateIndex;
    }
}
