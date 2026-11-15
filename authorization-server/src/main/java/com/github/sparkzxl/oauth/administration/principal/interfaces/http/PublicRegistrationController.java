package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.principal.interfaces.http.PublicAccountBrowserAccess;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountProcessResult;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationApplicationService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PublicAccountClientAddressResolver;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 匿名租户注册与密码重置 HTTP 接口
 * </p>
 * <p>
 * 接口层只负责请求字段白名单、调用聚合应用服务和应用层结果到 HTTP 语义的转换；
 * 租户校验、策略、限流、验证码、账号变更和审计均由应用服务编排。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:22:00
 */
@RestController
@RequestMapping("/{tenant}/registration")
public class PublicRegistrationController {

    private final PublicRegistrationApplicationService applicationService;
    private final PublicAccountClientAddressResolver clientAddressResolver;
    private final RequestContextScope requestContextScope;
    private final PublicAccountBrowserAccess browserAccess;

    /**
     * 创建匿名租户注册与密码重置 HTTP 接口
     *
     * @param applicationService    匿名租户账号流程聚合应用服务
     * @param clientAddressResolver 客户端地址解析器
     * @param requestContextScope   请求上下文作用域端口（公开入口按路径租户确定数据边界）
     * @param browserAccess         匿名 Cookie/CSRF/动作证明 HTTP 适配器
     */
    public PublicRegistrationController(PublicRegistrationApplicationService applicationService,
                                        PublicAccountClientAddressResolver clientAddressResolver,
                                        RequestContextScope requestContextScope,
                                        PublicAccountBrowserAccess browserAccess) {
        this.applicationService = applicationService;
        this.clientAddressResolver = clientAddressResolver;
        this.requestContextScope = requestContextScope;
        this.browserAccess = browserAccess;
    }

    /**
     * 查询租户公开注册策略
     *
     * @param tenant 租户 ID
     * @return 注册策略响应
     */
    @GetMapping("/policy")
    public ResponseEntity<Map<String, Object>> policy(@PathVariable String tenant) {
        return noStore(applicationService.policy(tenant));
    }

    /**
     * 启动独立注册流程
     *
     * @param tenant      租户 ID
     * @param request     启动请求
     * @param httpRequest HTTP 请求
     * @return 注册流程 ID 响应
     */
    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> start(@PathVariable String tenant,
                                                     @RequestBody PublicRegistrationStartDTO request,
                                                     HttpServletRequest httpRequest) {
        requireStrict(request);
        return browserAccess.initialize(httpRequest, noStore(applicationService.start(tenant, request.getMethod(),
                clientAddressResolver.resolve(httpRequest))), tenant, "registration", "registrationId");
    }

    /**
     * 签发独立注册验证码
     *
     * @param tenant      租户 ID
     * @param request     验证码请求
     * @param httpRequest HTTP 请求
     * @return 统一模糊响应
     */
    @PostMapping("/verification-code")
    public ResponseEntity<Map<String, Object>> verificationCode(@PathVariable String tenant,
                                                                @RequestBody PublicRegistrationCodeDTO request,
                                                                HttpServletRequest httpRequest) {
        requireStrict(request);
        Optional<Map<String, Object>> grant = browserAccess.authorize(httpRequest, request.getRegistrationId(),
                tenant, "registration", "SEND_CODE");
        if (!grant.isPresent()) {
            return browserAccess.reject(403);
        }
        return browserAccess.finish(noStore(applicationService.issueRegistrationCode(tenant, request.getRegistrationId(),
                request.getIdentifier(), request.getChallengeResponse(),
                clientAddressResolver.resolve(httpRequest))), grant.get());
    }

    /**
     * 完成独立注册并创建租户用户
     *
     * @param tenant      租户 ID
     * @param request     注册完成请求
     * @param httpRequest HTTP 请求
     * @return 注册结果响应
     */
    @PostMapping("/complete")
    public ResponseEntity<Map<String, Object>> complete(@PathVariable String tenant,
                                                        @RequestBody PublicRegistrationCompleteDTO request,
                                                        HttpServletRequest httpRequest) {
        requireStrict(request);
        Optional<Map<String, Object>> grant = browserAccess.authorize(httpRequest, request.getRegistrationId(),
                tenant, "registration", "COMPLETE");
        if (!grant.isPresent()) {
            return browserAccess.reject(403);
        }
        requestContextScope.bindTenant(tenant);
        return browserAccess.finish(noStore(applicationService.complete(tenant, request.getRegistrationId(),
                request.getIdentifier(), request.getVerificationCode(), request.getPassword(),
                request.getTermsVersion(), request.getTermsAccepted(), clientAddressResolver.resolve(httpRequest))), grant.get());
    }

    /**
     * 启动密码重置流程
     *
     * @param tenant      租户 ID
     * @param request     密码重置启动请求
     * @param httpRequest HTTP 请求
     * @return 重置流程 ID 响应
     */
    @PostMapping("/password-reset/start")
    public ResponseEntity<Map<String, Object>> resetStart(@PathVariable String tenant,
                                                          @RequestBody PublicPasswordResetStartDTO request,
                                                          HttpServletRequest httpRequest) {
        requireStrict(request);
        return browserAccess.initialize(httpRequest, noStore(applicationService.resetStart(tenant, request.getIdentifier(),
                clientAddressResolver.resolve(httpRequest))), tenant, "password-reset", "resetId");
    }

    /**
     * 签发密码重置验证码
     *
     * @param tenant      租户 ID
     * @param request     验证码请求
     * @param httpRequest HTTP 请求
     * @return 统一模糊响应
     */
    @PostMapping("/password-reset/verification-code")
    public ResponseEntity<Map<String, Object>> resetCode(@PathVariable String tenant,
                                                         @RequestBody PublicPasswordResetCodeDTO request,
                                                         HttpServletRequest httpRequest) {
        requireStrict(request);
        Optional<Map<String, Object>> grant = browserAccess.authorize(httpRequest, request.getResetId(),
                tenant, "password-reset", "SEND_CODE");
        if (!grant.isPresent()) {
            return browserAccess.reject(403);
        }
        return browserAccess.finish(noStore(applicationService.resetCode(tenant, request.getResetId(),
                request.getIdentifier(), request.getChallengeResponse(), clientAddressResolver.resolve(httpRequest))), grant.get());
    }

    /**
     * 校验验证码并完成密码重置
     *
     * @param tenant      租户 ID
     * @param request     密码重置完成请求
     * @param httpRequest HTTP 请求
     * @return 密码重置结果响应
     */
    @PostMapping("/password-reset/complete")
    public ResponseEntity<Map<String, Object>> resetComplete(@PathVariable String tenant,
                                                             @RequestBody PublicPasswordResetCompleteDTO request,
                                                             HttpServletRequest httpRequest) {
        requireStrict(request);
        Optional<Map<String, Object>> grant = browserAccess.authorize(httpRequest, request.getResetId(),
                tenant, "password-reset", "COMPLETE");
        if (!grant.isPresent()) {
            return browserAccess.reject(403);
        }
        return browserAccess.finish(noStore(applicationService.resetComplete(tenant, request.getResetId(),
                request.getIdentifier(), request.getVerificationCode(), request.getPassword(),
                clientAddressResolver.resolve(httpRequest))), grant.get());
    }

    /**
     * 恢复注册动作许可，不触发验证码投递或账号写入。
     *
     * @param tenant 路径租户
     * @param request 流程与所需动作
     * @param httpRequest 独立 Cookie/CSRF 证明
     * @return 当前后继许可或统一拒绝
     */
    @PostMapping("/recover")
    public ResponseEntity<Map<String, Object>> recover(@PathVariable String tenant,
            @RequestBody PublicAccountRecoverDTO request, HttpServletRequest httpRequest) {
        requireStrict(request);
        return browserAccess.recover(httpRequest, request.getFlowId(), tenant, "registration", request.getAction());
    }

    /**
     * 恢复密码重置动作许可；用途由路径固定，不能由 caller 切换。
     *
     * @param tenant 路径租户
     * @param request 流程与所需动作
     * @param httpRequest 独立 Cookie/CSRF 证明
     * @return 当前后继许可或统一拒绝
     */
    @PostMapping("/password-reset/recover")
    public ResponseEntity<Map<String, Object>> resetRecover(@PathVariable String tenant,
            @RequestBody PublicAccountRecoverDTO request, HttpServletRequest httpRequest) {
        requireStrict(request);
        return browserAccess.recover(httpRequest, request.getFlowId(), tenant, "password-reset", request.getAction());
    }

    /**
     * 校验严格请求模型未携带未知字段
     *
     * @param request 请求体
     * @throws IllegalArgumentException 请求体或字段非法时抛出
     */
    private static void requireStrict(StrictPublicRegistrationDTO request) {
        if (request == null || request.hasUnexpectedFields()) {
            throw new IllegalArgumentException("请求字段无效");
        }
    }

    /**
     * 将应用层处理结果映射为禁止缓存的 HTTP 响应
     *
     * @param result 应用层处理结果
     * @return HTTP 响应
     */
    private static ResponseEntity<Map<String, Object>> noStore(PublicAccountProcessResult result) {
        return ResponseEntity.status(httpStatus(result.status()))
                .cacheControl(CacheControl.noStore())
                .body(result.body());
    }

    /**
     * 映射应用层处理状态到 HTTP 状态码
     *
     * @param status 应用层处理状态
     * @return HTTP 状态码
     */
    private static HttpStatus httpStatus(PublicAccountProcessResult.Status status) {
        switch (status) {
            case CREATED:
                return HttpStatus.CREATED;
            case ACCEPTED:
                return HttpStatus.ACCEPTED;
            case INVALID:
                return HttpStatus.BAD_REQUEST;
            case THROTTLED:
                return HttpStatus.TOO_MANY_REQUESTS;
            case SUCCESS:
            default:
                return HttpStatus.OK;
        }
    }
}
