package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import java.io.IOException;
import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 全局表写操作平台管理员守卫（A-11，2026-11-05）。
 *
 * <p>ignore-table 全局表不受隐式租户过滤；对登记在 {@link GlobalTableRegistry}
 * 基路径下的<b>写方法</b>（非 GET/HEAD/OPTIONS），要求当前上下文为平台管理员：
 * master 租户 + {@code userType=master}。读操作放行（控制台列表/详情仍可用）；
 * 上下文缺失一律 fail-closed（403）。userType 由 admin 边界拦截器从令牌绑定，
 * 不读取请求头。</p>
 *
 * <p><b>守卫边界（勿高估）</b>：本拦截器只覆盖「本服务进程、HTTP 管理面」这一条写入
 * 路径。全局表是跨服务共享面，以下写入路径<b>不受本守卫约束</b>，各有归属：</p>
 * <ul>
 * <li>Dubbo 管理 SDK（administration-client-dubbo 消费方写管理数据）→ A-12/U8 消费方
 * allowlist + 跨租户校验；</li>
 * <li>其他服务进程直连同一数据库写全局表 → 部署契约约束（不得直写本服务表），仓库外
 * 无法用代码强制；</li>
 * <li>本进程非 HTTP 入口（Outbox、定时任务、内部服务）→ 由各自服务代码责任，表级闭环
 * 依赖 A-06/U8 的 Repository 级架构门禁（全局表 Repository 只能被平台管理员服务调用）。</li>
 * </ul>
 *
 * <p>完整 RBAC（{@code PLATFORM_ADMIN} 权限点）在 A-06/U8 落地后接管；本守卫是
 * HTTP 面的前置止血层，二者并存。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public class GlobalTableWriteGuardInterceptor implements HandlerInterceptor {

    private static final String MASTER_USER_TYPE = "master";

    /**
     * 查询动作前缀：POST 端点中路径末端动作以此开头的按读放行（0011 教训——
     * {@code POST /page}、{@code POST /list}、{@code GET getById} 等是查询语义，
     * 不能按 HTTP 方法误判为写）。
     */
    private static final String[] READ_ACTION_PREFIXES = {
            "get", "list", "query", "find", "search", "page", "tree", "count", "export", "routers", "by"};

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String method = request.getMethod() == null
                ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)
                || HttpMethod.OPTIONS.matches(method)) {
            return true;
        }
        if (isQueryAction(request.getRequestURI())) {
            return true;
        }
        OauthContext context = OauthContextHolder.current().orElse(null);
        if (context == null || !isPlatformAdmin(context)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    private boolean isQueryAction(String requestUri) {
        if (requestUri == null) {
            return false;
        }
        int slash = requestUri.lastIndexOf('/');
        String action = slash >= 0 ? requestUri.substring(slash + 1) : requestUri;
        String normalized = action.toLowerCase(Locale.ROOT);
        for (String prefix : READ_ACTION_PREFIXES) {
            if (normalized.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPlatformAdmin(OauthContext context) {
        if (!MASTER_USER_TYPE.equals(context.attribute("userType"))) {
            return false;
        }
        // 管理员租户（身份租户=master）用户可跨工作租户写全局表。
        Object actorTenantId = context.attribute("actorTenantId");
        return actorTenantId != null && OauthConstant.APP_ID_MASTER.equals(String.valueOf(actorTenantId));
    }
}
