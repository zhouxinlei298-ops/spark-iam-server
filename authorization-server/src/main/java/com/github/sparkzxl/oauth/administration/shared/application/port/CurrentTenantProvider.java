package com.github.sparkzxl.oauth.administration.shared.application.port;

/**
 * <p>
 * 当前请求租户读取端口（稳定契约，全仓库唯一租户读取端口）
 * </p>
 * <p>
 * 契约语义：
 * </p>
 * <ul>
 * <li><b>读取</b>：原值透传底层上下文——不 trim、不把空值转 null；调用方自行判空，
 * 是否需要租户由调用方决定。要求租户必须存在时使用
 * {@link AuthenticatedUserContext#requiredTenantId()} 的 fail-closed 语义，
 * 不得把空租户静默传给仓储查询或缓存键。</li>
 * <li><b>写入</b>：业务代码禁止直接读写宿主 ThreadLocal；运行期唯一写入者是
 * {@code ApolloOauthContextBinder}（受信入口触发）与 {@code RequestContextScope}
 * （{@code runAsTenant}/{@code bindTenant}），系统流经端口切换租户。</li>
 * <li><b>守护</b>：允许直接依赖 {@code RequestLocalContextHolder} 的类以白名单形式固化在
 * {@code RequestContextIsolationTest#SANCTIONED_REQUEST_CONTEXT_ADAPTORS}，
 * 新增条目必须写明理由；业务代码一律注入本端口。</li>
 * </ul>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface CurrentTenantProvider {

    /**
     * 读取当前请求租户标识。
     *
     * @return 当前租户标识；无租户上下文时为空或 null
     */
    String currentTenantId();

    /**
     * 读取身份租户（登录用户所属租户，即 actorTenantId）。
     *
     * <p>与 {@link #currentTenantId()}（工作租户）区分：管理员租户用户切换工作租户后，
     * 身份租户仍为登录租户。默认回落到工作租户以兼容既有实现。</p>
     *
     * @return 身份租户标识
     */
    default String currentActorTenantId() {
        return currentTenantId();
    }
}
