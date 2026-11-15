package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountOpaqueCredential;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationStatus;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore;
import com.github.sparkzxl.oauth.administration.principal.interfaces.http.PublicAccountBrowserAccess;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * 匿名公开账号 Cookie 与独立证明头的 HTTP 适配；不共享管理 BFF Cookie/CSRF。
 *
 * <p>流程绑定和一次消费由应用状态存储原子执行，本适配器只处理严格单值输入和响应。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
public class DefaultPublicAccountBrowserAccess implements PublicAccountBrowserAccess {
    public static final String COOKIE_NAME = "__Host-public-account";
    public static final String HTTP_COOKIE_NAME = "public-account";
    public static final String CSRF_HEADER = "X-Public-Account-CSRF";
    public static final String TICKET_HEADER = "X-Public-Account-Ticket";
    private final PublicRegistrationStateStore flows;
    private final PublicAccountRequestRateLimiter budgets;
    private final PublicAccountClientAddressResolver addresses;
    private final PublicAccountOperationJournal operations;
    private final PublicPasswordResetRevocationStatus revocations;
    private final DeploymentContract deploymentContract;

    /**
     * 创建匿名浏览器适配器，不读取管理面会话。
     *
     * @param flows      流程原子存储
     * @param budgets    恢复端点独立预算
     * @param addresses  可信来源解析
     * @param operations 已提交结果只读恢复
     * @param revocations 撤销待办最小终态投影
     * @param deploymentContract 部署浏览器 origin 契约
     */
    public DefaultPublicAccountBrowserAccess(PublicRegistrationStateStore flows, PublicAccountRequestRateLimiter budgets,
                                      PublicAccountClientAddressResolver addresses, PublicAccountOperationJournal operations,
                                      PublicPasswordResetRevocationStatus revocations,
                                      DeploymentContract deploymentContract) {
        this.flows = flows;
        this.budgets = budgets;
        this.addresses = addresses;
        this.operations = operations;
        this.revocations = revocations;
        this.deploymentContract = deploymentContract;
    }

    /**
     * 为成功 start 的唯一新流程初始化浏览器证明；绑定失败不交付半初始化流程。
     *
     * @param request  HTTP 请求
     * @param response 应用 start 的响应
     * @param tenant   路径租户
     * @param purpose  固定入口用途
     * @param idField  registrationId 或 resetId
     * @return 附带安全 Cookie 和初始证明的响应，失败为 503
     */
    public ResponseEntity<Map<String, Object>> initialize(HttpServletRequest request,
            ResponseEntity<Map<String, Object>> response, String tenant, String purpose, String idField) {
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            return response;
        }
        Object id = response.getBody().get(idField);
        if (!(id instanceof String)) {
            return reject(503);
        }
        String browser = browserCookie(request);
        if (browser == null) {
            // 重复或畸形既有 Cookie 不通过覆盖来修复，必须由浏览器清理后重新开始。
            if (hasBrowserCookie(request)) {
                return reject(403);
            }
            browser = PublicAccountOpaqueCredential.generate();
        }
        Optional<Map<String, Object>> grant = flows.bindBrowser((String) id, tenant, purpose, browser);
        if (!grant.isPresent()) {
            return reject(503);
        }
        Map<String, Object> body = new LinkedHashMap<>(response.getBody());
        body.putAll(grant.get());
        body.put("flowId", id);
        boolean secure = secureBrowserCookies();
        String cookie = ResponseCookie.from(cookieName(), browser).secure(secure).httpOnly(true)
                .sameSite("Lax").path("/").maxAge(Duration.ofMinutes(20)).build().toString();
        return ResponseEntity.status(response.getStatusCode()).headers(response.getHeaders())
                .header("Set-Cookie", cookie).body(body);
    }

    /**
     * 取得当前动作唯一许可，缺头、重复头或浏览器绑定错误不进入业务服务。
     *
     * @param request HTTP 请求
     * @param id      流程 ID
     * @param tenant  路径租户
     * @param purpose 后端固定用途
     * @param action  后端固定动作
     * @return 后继凭证；拒绝为空
     */
    public Optional<Map<String, Object>> authorize(HttpServletRequest request, String id, String tenant,
                                                  String purpose, String action) {
        if (!validId(id)) {
            return Optional.empty();
        }
        return flows.claimBrowser(id, tenant, purpose, browserCookie(request),
                singleHeader(request, CSRF_HEADER), singleHeader(request, TICKET_HEADER), action, false);
    }

    /**
     * 恢复动作凭证或只读查询已提交结果；不要求旧票据，不执行邮件投递或账号写入。
     *
     * @param request HTTP 请求
     * @param id      流程 ID
     * @param tenant  路径租户
     * @param purpose 固定入口用途
     * @param action  受状态存储限制的恢复动作
     * @return 后继证明、已提交的最小结果分类或统一拒绝
     */
    public ResponseEntity<Map<String, Object>> recover(HttpServletRequest request, String id, String tenant,
                                                      String purpose, String action) {
        if (!validId(id) || !budgets.allow(tenant, "browser-recover", id, addresses.resolve(request),
                10, Duration.ofMinutes(1))) {
            return reject(429);
        }
        Optional<Map<String, Object>> result = flows.claimBrowser(id, tenant, purpose, browserCookie(request),
                singleHeader(request, CSRF_HEADER), null, action, true);
        if (!result.isPresent()) {
            return reject(403);
        }
        // 先核验浏览器与 CSRF，再按可信绑定查询数据库；恢复不持有密码，也不执行业务回调。
        if ("registration".equals(purpose) || "password-reset".equals(purpose)) {
            try {
                Optional<PublicAccountOperationResult> committed = operations.completed(tenant, purpose, id);
                if (committed.isPresent()) {
                    String status = committed.get().getResultCode();
                    Map<String, Object> body = new LinkedHashMap<>();
                    if ("password-reset".equals(purpose)) {
                        if (!"PASSWORD_RESET".equals(status)) { return reject(503); }
                        String revocation = revocations.status(tenant, id);
                        if ("COMPLETED".equals(revocation)) {
                            body.put("status", "PASSWORD_RESET_COMPLETED");
                            body.put("nextAction", "LOGIN");
                        } else if ("PENDING".equals(revocation) || "RETRY".equals(revocation)
                                || "PROCESSING".equals(revocation)) {
                            body.put("status", "PASSWORD_RESET_PENDING");
                            body.put("nextAction", "WAIT_FOR_REVOCATION");
                        } else {
                            return reject(503);
                        }
                    } else {
                        if (!("ACTIVE".equals(status) || "PENDING_APPROVAL".equals(status))) { return reject(503); }
                        body.put("status", status);
                        body.put("nextAction", "PENDING_APPROVAL".equals(status) ? "WAIT_FOR_APPROVAL" : "LOGIN");
                    }
                    return ResponseEntity.ok().header("Cache-Control", "no-store").body(body);
                }
            } catch (RuntimeException unavailable) {
                return reject(503);
            }
        }
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(result.get());
    }

    /**
     * 合并后继凭证；已提交及等待撤销的响应不交付新的写入许可。
     *
     * @param response 待处理的 HTTP 响应
     * @param grant    本次动作产生的后继证明
     * @return 附带允许交付证明的响应；已提交或等待撤销时不附加写入许可
     */
    public ResponseEntity<Map<String, Object>> finish(ResponseEntity<Map<String, Object>> response,
                                                     Map<String, Object> grant) {
        if (response.getStatusCodeValue() == 201 || (response.getBody() != null
                && ("LOGIN".equals(response.getBody().get("nextAction"))
                    || "WAIT_FOR_REVOCATION".equals(response.getBody().get("nextAction"))))) {
            return response;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (response.getBody() != null) {
            body.putAll(response.getBody());
        }
        body.putAll(grant);
        return ResponseEntity.status(response.getStatusCode()).headers(response.getHeaders()).body(body);
    }

    /**
     * 返回固定分类，绝不携带原始凭证或失败详情。
     *
     * @param status 公开拒绝响应的 HTTP 状态码
     * @return 不包含凭据和内部失败详情的拒绝响应
     */
    public ResponseEntity<Map<String, Object>> reject(int status) {
        return ResponseEntity.status(status).header("Cache-Control", "no-store")
                .body(Collections.singletonMap("message", "公开账号流程被拒绝或已过期"));
    }

    private static boolean validId(String id) {
        return id != null && id.matches("[A-Za-z0-9-]{1,64}");
    }

    private static String singleHeader(HttpServletRequest request, String name) {
        java.util.Enumeration<String> values = request.getHeaders(name);
        if (values == null || !values.hasMoreElements()) {
            return null;
        }
        String value = values.nextElement();
        return values.hasMoreElements() ? null : value;
    }

    private boolean secureBrowserCookies() {
        return "https".equalsIgnoreCase(deploymentContract.browserOrigin().getScheme());
    }

    private String cookieName() {
        return secureBrowserCookies() ? COOKIE_NAME : HTTP_COOKIE_NAME;
    }

    private boolean hasBrowserCookie(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookieName().equals(cookie.getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private String browserCookie(HttpServletRequest request) {
        String result = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookieName().equals(cookie.getName())) {
                    if (result != null || !PublicAccountOpaqueCredential.digest(cookie.getValue()).isPresent()) {
                        return null;
                    }
                    result = cookie.getValue();
                }
            }
        }
        return result;
    }
}
