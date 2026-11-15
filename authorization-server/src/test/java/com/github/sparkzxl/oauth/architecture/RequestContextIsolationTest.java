package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * <p>
 * 请求上下文隔离契约（稳定契约，勿随意放宽）
 * </p>
 * <p>
 * 契约三条：
 * </p>
 * <ul>
 * <li><b>写入唯一</b>：运行期 ThreadLocal/MDC 的唯一写入者是 {@code ApolloOauthContextBinder}
 * （由 {@code IamAdminBearerInterceptor} 与协议端点上下文源触发）与 {@code RequestContextScope}
 * （{@code runAsTenant}/{@code bindTenant}）；唯一例外是停服窗口的离线维护工具
 * {@code FlowContentHashTool}。</li>
 * <li><b>读取端口化</b>：业务层（{@code application}/{@code interfaces}）只能经
 * {@code administration.shared.application.port} 端口消费：
 * {@code CurrentTenantProvider}/{@code CurrentSubjectProvider}（原值读取，允许缺省）、
 * {@code AuthenticatedUserContext}（fail-closed）、{@code RequestContextScope}（租户切换）。
 * 直接引用 {@code RequestLocalContextHolder} 会让"租户从哪里来"重新散落回业务代码，
 * 并在上下文缺失时静默退化为 {@code tenant_id = 'null'}。</li>
 * <li><b>触碰白名单</b>：全仓库只有 {@link #SANCTIONED_REQUEST_CONTEXT_ADAPTORS} 登记的
 * 宿主适配器允许依赖 {@code RequestLocalContextHolder}；新增条目必须写明理由，
 * 并优先考虑改为注入端口。白名单只减不增是本契约的收敛方向。</li>
 * </ul>
 *
 * @author zhouxinlei
 * @version 1.1
 * @since 2026-09-23 00:00:00
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class RequestContextIsolationTest {

    private static final String REQUEST_CONTEXT_HOLDER = "com.github.sparkzxl.core.context.RequestLocalContextHolder";

    /**
     * 允许直接依赖宿主请求上下文的全部类（字节码级白名单）：
     * <ul>
     * <li>shared 端口实现（四个）：RequestContextCurrentTenantProvider、
     * RequestContextCurrentSubjectProvider、RequestContextAuthenticatedUserContext、RequestLocalContextScope</li>
     * <li>上下文唯一写入者：ApolloOauthContextBinder</li>
     * <li>租户信任边界（A-03，2026-11-05）：TenantContextTrustInterceptor 在 order -200
     * 对不可信路由清空 BootContextFilter 写入的 tenantId 头 ThreadLocal——清空正是该
     * 横切边界的职责，无法经端口表达；保留头路由由 ApolloOauthContextBinder 覆写</li>
     * <li>SDK 出站适配器：TenantContextResolver（实现 data-gateway-sdk 的 TenantResolver）</li>
     * <li>iam 侧登记豁免：SmsCodeServiceImpl（短信验证码缓存键）、
     * V2FlowSelectionResolver（OauthContext 属性缺失时回退 ThreadLocal）——
     * 待 iam 建立自己的租户协作端口后收敛</li>
     * <li>离线维护工具（停服窗口逐租户写入）：FlowContentHashTool</li>
     * </ul>
     */
    private static final String SANCTIONED_REQUEST_CONTEXT_ADAPTORS = String.join("|",
            Pattern.quote("com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider"),
            Pattern.quote("com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentSubjectProvider"),
            Pattern.quote("com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext"),
            Pattern.quote("com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestLocalContextScope"),
            Pattern.quote("com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder"),
            Pattern.quote("com.github.sparkzxl.oauth.administration.shared.infrastructure.security.TenantContextTrustInterceptor"),
            Pattern.quote("com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter.TenantContextResolver"),
            Pattern.quote("com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SmsCodeServiceImpl"),
            Pattern.quote("com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.V2FlowSelectionResolver"),
            Pattern.quote("com.github.sparkzxl.oauth.bootstrap.flowhash.FlowContentHashTool"));

    @ArchTest
    static final ArchRule businessLayersMustNotTouchHostRequestContext =
            noClasses().that().resideInAnyPackage(
                            "com.github.sparkzxl.oauth..application..",
                            "com.github.sparkzxl.oauth..interfaces..")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName(REQUEST_CONTEXT_HOLDER)
                    .because("请求上下文只能由基础设施端口读取，业务层直接引用会绕过 fail-closed 与单一写入者约定");

    @ArchTest
    static final ArchRule requestContextHolderAccessMustBeConfinedToSanctionedAdapters =
            noClasses().that()
                    .haveNameNotMatching(SANCTIONED_REQUEST_CONTEXT_ADAPTORS)
                    .should().dependOnClassesThat().haveFullyQualifiedName(REQUEST_CONTEXT_HOLDER)
                    .because("触碰宿主请求上下文的类必须登记在本测试的白名单并写明理由；"
                            + "业务代码请改为注入 CurrentTenantProvider/AuthenticatedUserContext/RequestContextScope 端口，"
                            + "白名单只减不增");
}
