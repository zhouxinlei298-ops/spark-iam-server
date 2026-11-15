package com.github.sparkzxl.oauth.architecture;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 0020 认证切换表的多租户契约测试。
 * </p>
 * <p>
 * {@code sys_passkey_credential}、{@code sys_webauthn_challenge}、{@code sys_user_verification_credential}、
 * {@code sys_recovery_code}、{@code sys_verification_challenge}、{@code sys_application_verification_policy}
 * 都带有 {@code tenant_id}。上下文绑定收敛（P0–P4：一次绑定 + 端点范围分发 + 交互接口层绑定）之后，
 * 访问这些表的每条路径都在请求边界或交互接口层绑定了一次租户，因此 P5 重新开启 MyBatis-Plus 隐式租户拦截：
 * 拦截器会对这些表追加 {@code tenant_id = RequestLocalContextHolder.getTenantId()}。隐式条件是<b>追加</b>条件，
 * 不替代显式谓词，因此约定：
 * </p>
 * <ol>
 *   <li>每个 Mapper 接口<b>不得</b>使用类型级 {@code @InterceptorIgnore(tenantLine = "true")} 关闭隐式拼接
 *       （关闭即意味着上下文与数据不一致时可静默命中其它租户的行）；</li>
 *   <li>方法级 {@code @InterceptorIgnore(tenantLine = "true")} 只允许用于 {@link #TENANT_LINE_IGNORED_METHODS}
 *       登记的方法（051 敏感操作步进：工作租户上下文按主体归属租户访问因子），且该方法必须显式绑定
 *       {@code tenant_id} 或登记为不透明主键流转——隔离完全由显式谓词承担，新增必须显式评审；</li>
 *   <li>自定义 SQL 必须显式绑定 {@code tenant_id}，除按服务端生成的不透明主键（challengeId 等）流转，
 *       且该主键只在已校验租户的认领/读取之后使用——此类方法登记在下面的白名单中，新增必须显式评审；
 *       显式谓词与隐式条件不一致时命中 0 行，fail-closed；</li>
 *   <li>访问这些表的路径必须登记在 {@link #CONTEXT_BINDING_MATRIX} 中，说明绑定入口；新增访问路径必须先补齐绑定。</li>
 * </ol>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
class AuthenticationMapperTenantContractTest {

    /**
     * 0020 认证切换表，全部含 tenant_id。
     */
    private static final Set<String> CUTOVER_TENANT_TABLES = new TreeSet<>(Arrays.asList(
            "sys_passkey_credential",
            "sys_webauthn_challenge",
            "sys_user_verification_credential",
            "sys_recovery_code",
            "sys_verification_challenge",
            "sys_application_verification_policy"));

    /**
     * 允许不显式绑定 tenant_id 的方法：按服务端生成的不透明主键流转，租户在认领/读取阶段已校验。
     */
    private static final Map<String, String> OPAQUE_ID_KEYED_METHODS = new LinkedHashMap<>();

    /**
     * 允许方法级忽略隐式租户拼接的方法（051 敏感操作步进：管理员切换工作租户后，请求上下文是工作租户，
     * 因子属于主体归属租户）。登记即评审：隔离只由显式 tenant_id 或不透明主键承担。
     */
    private static final Map<String, String> TENANT_LINE_IGNORED_METHODS = new LinkedHashMap<>();

    /**
     * 0020 六表的 Mapper（反射校验注解用）。
     */
    private static final List<String> CUTOVER_MAPPERS = Arrays.asList(
            "com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper",
            "com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper",
            "com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.UserVerificationCredentialMapper",
            "com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.VerificationChallengeMapper",
            "com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.RecoveryCodeMapper",
            "com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationVerificationPolicyMapper");

    /**
     * P5 上下文覆盖矩阵：访问 0020 六表的每条路径 → 绑定入口 → 覆盖状态。
     *
     * <p>未登记的新访问路径必须先补齐绑定，否则隐式拦截会让查询/更新静默命中 0 行。</p>
     */
    private static final Map<String, String> CONTEXT_BINDING_MATRIX = new LinkedHashMap<>();

    static {
        CONTEXT_BINDING_MATRIX.put("/admin/personal/passkeys/**",
                "IamAdminBearerInterceptor → ApolloOauthContextBinder（/admin/** 请求边界绑定）");
        CONTEXT_BINDING_MATRIX.put("/admin/personal/verification-credentials/**",
                "IamAdminBearerInterceptor → ApolloOauthContextBinder（/admin/** 请求边界绑定）");
        CONTEXT_BINDING_MATRIX.put("/oauth/interactions/{id}（GET）",
                "ApolloInteractionContextRunner（控制器内绑定一次）");
        CONTEXT_BINDING_MATRIX.put("/oauth/interactions/resume|deny|social/authorize（POST）",
                "ApolloInteractionContextRunner（控制器内绑定一次）");
        CONTEXT_BINDING_MATRIX.put("/oauth/interactions/social/callback",
                "ApolloInteractionContextRunner（state → interactionId → 控制器内绑定一次）");
        CONTEXT_BINDING_MATRIX.put("/oauth/token（extension_password + 2FA、social_login_ticket、refresh 等）",
                "OAuth2ContextAttributeFilter + ProtocolEndpointOauthContextResolver +"
                        + " ApolloClientContextSource（请求边界一次绑定）");
        CONTEXT_BINDING_MATRIX.put("/bff/** 转发到上述端点",
                "转发后由服务端端点对应的绑定入口覆盖");
        CONTEXT_BINDING_MATRIX.put("/admin/sensitive-operation/**（051 步进因子查询/校验）",
                "IamAdminBearerInterceptor 绑定工作租户；因子按主体归属租户访问，走 TENANT_LINE_IGNORED_METHODS"
                        + " 登记的方法级忽略 + 显式 tenant_id");
    }

    static {
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#completeIfVerifying",
                "按已认领的 challengeId 消费；claimForVerification 已绑定 tenant/client/interaction/purpose");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#failActiveChallenge",
                "按 challengeId 关闭 PENDING/VERIFYING 记录；租户在认领或策略校验阶段校验");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#invalidatePending",
                "按不透明 interactionId 失效 pending；interaction 由服务端签发且一次使用");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#completeIfVerifyingForStepUp",
                "步进专用：按已认领的 challengeId 消费；claimForVerificationForStepUp 已绑定归属租户");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#failActiveChallengeForStepUp",
                "步进专用：按 challengeId 关闭 PENDING/VERIFYING 记录；租户在认领阶段校验");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#invalidatePendingForStepUp",
                "步进专用：按不透明 interactionId 失效 pending；interaction 由服务端签发且一次使用");
        OPAQUE_ID_KEYED_METHODS.put("VerificationChallengeMapper#complete",
                "按已认领的 challengeId 消费；claim 已绑定 tenant/client/interaction/method");
        OPAQUE_ID_KEYED_METHODS.put("VerificationChallengeMapper#failOrLock",
                "按已认领的 challengeId 记录失败；claim 已绑定租户");
        OPAQUE_ID_KEYED_METHODS.put("UserVerificationCredentialMapper#activatePending",
                "按已按租户读取的凭据主键激活");
        OPAQUE_ID_KEYED_METHODS.put("PasskeyCredentialMapper#selectByCredentialIdForStepUp",
                "步进专用：按全局唯一 credential_id（uk_passkey_credential_id）回查；WebAuthn 框架按租户/状态/userHandle 回校");
        OPAQUE_ID_KEYED_METHODS.put("WebAuthnChallengeMapper#selectByIdForStepUp",
                "步进专用：按服务端生成的不透明 challengeId 读取；PENDING/过期由存储层判定，租户由 RP 绑定与认领回校");
    }

    static {
        TENANT_LINE_IGNORED_METHODS.put("UserVerificationCredentialMapper#findActiveForStepUp",
                "步进因子查询：工作租户上下文按主体归属租户读取，显式 tenant_id");
        TENANT_LINE_IGNORED_METHODS.put("UserVerificationCredentialMapper#recordSuccessForStepUp",
                "步进 TOTP 校验成功回写：显式 tenant_id 取自已读出的凭据");
        TENANT_LINE_IGNORED_METHODS.put("UserVerificationCredentialMapper#recordFailureForStepUp",
                "步进 TOTP 校验失败计数：显式 tenant_id 取自已读出的凭据（跨租户时不得静默漏计）");
        TENANT_LINE_IGNORED_METHODS.put("PasskeyCredentialMapper#selectActiveByUserForStepUp",
                "步进可达性与 allowCredentials：显式归属租户");
        TENANT_LINE_IGNORED_METHODS.put("PasskeyCredentialMapper#selectByCredentialIdForStepUp",
                "步进断言凭据回查：全局唯一 credential_id，框架回校租户");
        TENANT_LINE_IGNORED_METHODS.put("PasskeyCredentialMapper#selectFirstActiveByUserHandleForStepUp",
                "步进发现式解析：显式归属租户 + userHandle");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#selectByIdForStepUp",
                "步进按不透明 challengeId 读取：不拼隐式租户，租户由 RP 绑定与认领回校");
        TENANT_LINE_IGNORED_METHODS.put("PasskeyCredentialMapper#updateAuthenticationStateForStepUp",
                "步进断言后签名计数回写：显式归属租户");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#claimForVerificationForStepUp",
                "步进挑战认领：显式归属 tenant_id/client/interaction/purpose");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#selectByIdAndTenantForStepUp",
                "步进挑战认领后读取：显式归属 tenant_id");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#completeIfVerifyingForStepUp",
                "步进挑战消费：按已认领的不透明 challengeId");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#failActiveChallengeForStepUp",
                "步进挑战失败：按已认领的不透明 challengeId");
        TENANT_LINE_IGNORED_METHODS.put("WebAuthnChallengeMapper#invalidatePendingForStepUp",
                "步进挑战签发前失效旧挑战：交互标识由服务端签发且一次使用");
    }

    private static final Pattern SQL_METHOD = Pattern.compile(
            "@(Select|Update|Insert|Delete)\\s*\\(([^)]*)\\)\\s*(?:@[A-Za-z]+(?:\\([^)]*\\))?\\s*)*"
                    + "[A-Za-z<>,\\[\\]\\s]+?\\s([a-zA-Z0-9_]+)\\s*\\(",
            Pattern.DOTALL);
    private static final Pattern TABLE_REFERENCE = Pattern.compile("(sys_[a-z_]+)");

    /**
     * 0020 认证切换表的每个 Mapper 都必须纳入隐式租户拦截（不得声明类型级 tenantLine 忽略）。
     *
     * @throws ClassNotFoundException Mapper 类不可加载
     */
    @Test
    void cutoverTableMappersMustStayInsideTheImplicitTenantLine() throws ClassNotFoundException {
        List<String> violations = new ArrayList<>();
        for (String mapperClassName : CUTOVER_MAPPERS) {
            Class<?> mapper = Class.forName(mapperClassName);
            if (ignoresTenantLine(mapper.getAnnotation(InterceptorIgnore.class))) {
                violations.add(mapper.getSimpleName() + " 声明了类型级 @InterceptorIgnore(tenantLine = \"true\")");
            }
        }
        assertThat(violations).as("0020 表 Mapper 必须保留隐式租户拦截（禁止类型级忽略）").isEmpty();
    }

    /**
     * 方法级忽略隐式租户拼接必须登记评审，且隔离必须由显式 tenant_id 或已登记的不透明主键承担。
     *
     * @throws ClassNotFoundException Mapper 类不可加载
     */
    @Test
    void methodLevelTenantLineIgnoresAreRegisteredAndExplicitlyScoped() throws ClassNotFoundException {
        Set<String> unregistered = new TreeSet<>();
        Set<String> unscoped = new TreeSet<>();
        Set<String> ignored = new TreeSet<>();
        for (String mapperClassName : CUTOVER_MAPPERS) {
            Class<?> mapper = Class.forName(mapperClassName);
            for (Method method : mapper.getDeclaredMethods()) {
                if (!ignoresTenantLine(method.getAnnotation(InterceptorIgnore.class))) {
                    continue;
                }
                String key = mapper.getSimpleName() + "#" + method.getName();
                ignored.add(key);
                if (!TENANT_LINE_IGNORED_METHODS.containsKey(key)) {
                    unregistered.add(key);
                }
                if (!statementOf(method).contains("tenant_id") && !OPAQUE_ID_KEYED_METHODS.containsKey(key)) {
                    unscoped.add(key);
                }
            }
        }
        assertThat(unregistered).as("方法级 tenantLine 忽略必须登记到 TENANT_LINE_IGNORED_METHODS").isEmpty();
        assertThat(unscoped).as("忽略隐式拼接的方法必须显式绑定 tenant_id 或登记为不透明主键").isEmpty();
        // 白名单与实现双向一致：登记了却未声明注解的条目同样视为漂移。
        assertThat(ignored).as("TENANT_LINE_IGNORED_METHODS 与方法级注解必须一致")
                .isEqualTo(new TreeSet<>(TENANT_LINE_IGNORED_METHODS.keySet()));
    }

    private static boolean ignoresTenantLine(InterceptorIgnore annotation) {
        return annotation != null && "true".equalsIgnoreCase(annotation.tenantLine());
    }

    private static String statementOf(Method method) {
        Select select = method.getAnnotation(Select.class);
        if (select != null) {
            return String.join(" ", select.value());
        }
        Update update = method.getAnnotation(Update.class);
        return update == null ? "" : String.join(" ", update.value());
    }

    /**
     * {@code ForStepUp} 步进专用方法只允许步进链路及其仓储适配器调用（051 租户隔离边界）：
     * 登录、交互、个人自服务共享路径必须走隐式租户双保险的共享方法。
     */
    @Test
    void stepUpMethodsAreOnlyReachableFromTheSensitiveOperationFlow() throws IOException {
        List<String> allowedFiles = Arrays.asList(
                // Mapper 接口自身：ForStepUp 方法的声明落点
                "infrastructure/mapper/",
                // 步进仓储端口：ForStepUp 仓储方法的声明落点
                "domain/repository/UserVerificationCredentialRepository.java",
                "domain/repository/PasskeyCredentialRepository.java",
                // 步进应用层（因子服务、挑战服务、守卫等）
                "application/sensitive/",
                // 步进装配：隔离存储的构造点
                "infrastructure/config/ApolloSensitiveOperationConfiguration.java",
                // 仓储适配器：ForStepUp 仓储方法的实现落点与步进专用 WebAuthn 存储
                "infrastructure/repository/UserVerificationCredentialRepositoryImpl.java",
                "infrastructure/repository/PasskeyCredentialRepositoryImpl.java",
                "infrastructure/repository/StepUpWebAuthnCredentialStore.java",
                "infrastructure/repository/StepUpWebAuthnChallengeStore.java");
        Set<String> violations = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sourceRoot())) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".java"))
                    .collect(Collectors.toList())) {
                String source = read(file);
                if (!source.contains("ForStepUp")) {
                    continue;
                }
                String relative = sourceRoot().relativize(file).toString().replace('\\', '/');
                boolean allowed = allowedFiles.stream().anyMatch(fragment ->
                        (fragment.endsWith(".java")
                                ? relative.endsWith("com/github/sparkzxl/oauth/iam/authorization/" + fragment)
                                : relative.contains(fragment)));
                if (!allowed) {
                    violations.add(relative);
                }
            }
        }
        assertThat(violations)
                .as("ForStepUp 方法只允许步进链路与仓储适配器引用：%s", violations)
                .isEmpty();
    }

    /**
     * P5 上下文覆盖矩阵必须覆盖六表的全部已知访问路径，且绑定入口不能为空。
     */
    @Test
    void everyKnownAccessPathIsRegisteredWithABindingEntryPoint() {
        assertThat(CONTEXT_BINDING_MATRIX).hasSizeGreaterThanOrEqualTo(7);
        assertThat(CONTEXT_BINDING_MATRIX).allSatisfy((path, entryPoint) -> {
            assertThat(path).isNotBlank();
            assertThat(entryPoint).isNotBlank();
        });
        assertThat(CONTEXT_BINDING_MATRIX.keySet())
                .anySatisfy(path -> assertThat(path).contains("/admin/personal/passkeys"))
                .anySatisfy(path -> assertThat(path).contains("/oauth/interactions"))
                .anySatisfy(path -> assertThat(path).contains("/oauth/token"));
    }

    /**
     * 隐式拦截是追加条件：显式 tenant_id 谓词必须保留（双保险 + 不一致时 0 行 fail-closed）。
     *
     * @throws IOException 读取 Mapper 源码失败
     */
    @Test
    void implicitInterceptionDoesNotReplaceExplicitTenantPredicates() throws IOException {
        Set<String> missingExplicitTenant = new TreeSet<>();
        Set<String> scannedMethods = new TreeSet<>();
        for (Path mapper : mapperSources()) {
            String source = read(mapper);
            if (!referencesCutoverTable(source)) {
                continue;
            }
            String mapperName = mapper.getFileName().toString().replace(".java", "");
            Matcher matcher = SQL_METHOD.matcher(source);
            while (matcher.find()) {
                String statement = matcher.group(2);
                String key = mapperName + "#" + matcher.group(3);
                scannedMethods.add(key);
                if (!statement.contains("tenant_id") && !OPAQUE_ID_KEYED_METHODS.containsKey(key)) {
                    missingExplicitTenant.add(key);
                }
            }
        }
        assertThat(missingExplicitTenant).as("显式 tenant_id 谓词不得被隐式拦截替代").isEmpty();
        assertThat(scannedMethods.size()).isGreaterThanOrEqualTo(15);
    }

    /**
     * 双库静态检查：六表语句必须保持方言中立（显式传入时间，不调用 MySQL/KingbaseES 专属函数），
     * 这样隐式拼接 {@code tenant_id} 后语句在两个方言下都保持可解析。
     *
     * <p>真实数据库执行与双库集成验证不在本测试范围内，需在目标环境单独执行。</p>
     *
     * @throws IOException 读取 Mapper 源码失败
     */
    @Test
    void cutoverTableStatementsStayDialectNeutral() throws IOException {
        Set<String> dialectSpecific = new TreeSet<>();
        for (Path mapper : mapperSources()) {
            String source = read(mapper).toUpperCase(java.util.Locale.ROOT);
            if (!referencesCutoverTable(read(mapper))) {
                continue;
            }
            for (String token : new String[]{"NOW()", "CURRENT_TIMESTAMP", "SYSDATE", "GETDATE()", "::"}) {
                if (source.contains(token)) {
                    dialectSpecific.add(mapper.getFileName() + " → " + token);
                }
            }
        }
        assertThat(dialectSpecific)
                .as("0020 表语句不得依赖 MySQL/KingbaseES 专属时间或类型转换函数")
                .isEmpty();
    }

    /**
     * INSERT 路径的租户列必须来自实体映射（MyBatis-Plus 在 INSERT 已含 tenant_id 时跳过重复注入）。
     *
     * @throws IOException 读取实体源码失败
     */
    @Test
    void cutoverTableEntitiesMapTheTenantColumn() throws IOException {
        Path entityDirectory = sourceRoot().resolve(
                "com/github/sparkzxl/oauth/iam/authorization/infrastructure/entity");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(entityDirectory)) {
            for (Path entity : files.filter(path -> path.getFileName().toString().endsWith("Entity.java"))
                    .sorted().collect(Collectors.toList())) {
                String source = read(entity);
                Matcher tableMatcher = Pattern.compile("@TableName\\(\"([a-z_]+)\"\\)").matcher(source);
                if (!tableMatcher.find() || !CUTOVER_TENANT_TABLES.contains(tableMatcher.group(1))) {
                    continue;
                }
                if (!source.contains("tenantId")) {
                    missing.add(entity.getFileName() + " 缺少 tenantId 映射");
                }
            }
        }
        assertThat(missing).as("0020 表实体必须映射租户列").isEmpty();
    }

    /**
     * 后台任务不得直接访问 0020 六表：清理类任务必须逐租户遍历并显式绑定上下文后再访问。
     *
     * <p>当前实现不含此类任务（已核实）；一旦新增 {@code @Scheduled} 直接调用这些 Mapper，本测试会失败，
     * 强制先补齐"逐租户绑定 + 单租户失败隔离"的实现与矩阵登记。</p>
     *
     * @throws IOException 扫描生产源码失败
     */
    @Test
    void noScheduledTaskTouchesCutoverTablesWithoutTenantBinding() throws IOException {
        Set<String> violations = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sourceRoot())) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".java"))
                    .collect(Collectors.toList())) {
                String source = read(file);
                if (!source.contains("@Scheduled")) {
                    continue;
                }
                for (String mapper : new String[]{"PasskeyCredentialMapper", "WebAuthnChallengeMapper",
                        "UserVerificationCredentialMapper", "VerificationChallengeMapper", "RecoveryCodeMapper",
                        "ApplicationVerificationPolicyMapper"}) {
                    if (source.contains(mapper)) {
                        violations.add(file.getFileName() + " → " + mapper);
                    }
                }
            }
        }
        assertThat(violations)
                .as("后台任务访问 0020 表前必须逐租户显式绑定上下文并登记到覆盖矩阵")
                .isEmpty();
    }

    /**
     * 0020 认证切换表的自定义 SQL 必须显式绑定 tenant_id，或在白名单中登记为不透明主键流转。
     *
     * @throws IOException 读取 Mapper 源码失败
     */
    @Test
    void cutoverTableStatementsMustBindTenantExplicitlyOrBeRegistered() throws IOException {
        Set<String> unexpected = new TreeSet<>();
        java.util.List<String> scanned = new ArrayList<>();
        for (Path mapper : mapperSources()) {
            String source = read(mapper);
            if (!referencesCutoverTable(source)) {
                continue;
            }
            String mapperName = mapper.getFileName().toString().replace(".java", "");
            Matcher matcher = SQL_METHOD.matcher(source);
            while (matcher.find()) {
                String statement = matcher.group(2);
                String method = matcher.group(3);
                scanned.add(mapperName + "#" + method);
                if (statement.contains("tenant_id")) {
                    continue;
                }
                String key = mapperName + "#" + method;
                if (!OPAQUE_ID_KEYED_METHODS.containsKey(key)) {
                    unexpected.add(key);
                }
            }
        }
        assertThat(unexpected)
                .as("未绑定 tenant_id 的方法必须登记为不透明主键流转：%s", OPAQUE_ID_KEYED_METHODS.keySet())
                .isEmpty();
        // 防止解析正则失效导致测试空跑：0020 表的自定义 SQL 方法数量必须被真实扫描到。
        assertThat(scanned.size())
                .as("必须真实扫描到 0020 表的自定义 SQL 方法，当前为 %s", scanned)
                .isGreaterThanOrEqualTo(15);
    }

    private static boolean referencesCutoverTable(String source) {
        Matcher matcher = TABLE_REFERENCE.matcher(source);
        while (matcher.find()) {
            if (CUTOVER_TENANT_TABLES.contains(matcher.group(1))) {
                return true;
            }
        }
        return false;
    }

    private static List<Path> mapperSources() throws IOException {
        Path directory = sourceRoot().resolve(
                "com/github/sparkzxl/oauth/iam/authorization/infrastructure/mapper");
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(path -> path.getFileName().toString().endsWith("Mapper.java"))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static Path sourceRoot() {
        try {
            Path testClasses = Paths.get(AuthenticationMapperTenantContractTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path sourceRoot = moduleRoot.resolve("src/main/java");
            if (!Files.isDirectory(sourceRoot)) {
                throw new IllegalStateException("Cannot locate authorization-server source root: " + sourceRoot);
            }
            return sourceRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve authentication tenant contract source root", exception);
        }
    }
}
