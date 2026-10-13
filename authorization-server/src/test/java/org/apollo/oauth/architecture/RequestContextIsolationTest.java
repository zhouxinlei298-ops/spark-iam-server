package org.apollo.oauth.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * <p>
 * 业务层不得直读宿主请求上下文
 * </p>
 * <p>
 * 请求上下文（ThreadLocal/MDC）的唯一写入者是请求边界：{@code /admin/**} 由
 * {@code SparkIamAdminBearerInterceptor} 经 {@code ApolloOauthContextBinder} 绑定，公开入口按路径租户显式绑定。
 * 业务层（{@code application}/{@code interfaces}）只能经
 * 各自子域的 {@code application/port} 端口读写（如 {@code administration.shared.application.port} 的
 * {@code CurrentTenantProvider}/{@code CurrentSubjectProvider}/{@code RequestContextScope}/{@code AuthenticatedUserContext}，
 * {@code iam.protocol.application.port.CurrentActorProvider}）；直接引用
 * {@code RequestLocalContextHolder} 会让"租户从哪里来"重新散落回业务代码，并在上下文缺失时静默退化为
 * {@code tenant_id = 'null'}。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@AnalyzeClasses(packages = "org.apollo.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class RequestContextIsolationTest {

    private static final String REQUEST_CONTEXT_HOLDER = "com.github.sparkzxl.core.context.RequestLocalContextHolder";

    @ArchTest
    static final ArchRule businessLayersMustNotTouchHostRequestContext =
            noClasses().that().resideInAnyPackage(
                            "org.apollo.oauth..application..",
                            "org.apollo.oauth..interfaces..")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName(REQUEST_CONTEXT_HOLDER)
                    .because("请求上下文只能由基础设施端口读取，业务层直接引用会绕过 fail-closed 与单一写入者约定");
}
