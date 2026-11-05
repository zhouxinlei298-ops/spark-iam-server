package org.apollo.oauth.architecture;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * BFF 依赖的管理面路由契约测试。
 * </p>
 *
 * <p>背景（2026-09-15 P0）：{@code user-web-bff} 的会话装配依赖 {@code GET /admin/personal/info}，
 * 但提供该路由的控制器在重构中被整文件删除、调用方未同步迁移，同进程内恒 404，
 * 导致所有账号登录后落到 {@code /500}，而且只有运行时才会暴露。</p>
 *
 * <p>本测试把该缺陷变成可回归约束：扫描 {@code user-web-bff} 主源码中出现的具体
 * {@code /admin/**} 路径字面量，逐个断言授权服务器存在对应路由（类基础路径 + 方法路径）。
 * 删除/移动实现或改路径而忘记同步调用方，都会在这里失败。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
class BffAdministrationPathContractTest {

    private static final String BFF_SOURCE_ROOT = "user-web-bff/src/main/java";
    /**
     * 前端直接依赖的管理面 API 模块（跨仓库，仓库不在时该断言跳过）。
     */
    private static final List<String> SPA_ADMINISTRATION_API_MODULES = Arrays.asList(
            "spark-user-web/src/api/user.ts",
            "spark-user-web/src/api/passkeys.ts",
            "spark-user-web/src/api/verification-credentials.ts",
            "spark-user-web/src/api/application.ts",
            "spark-user-web/src/api/user-settings.ts",
            "spark-user-web/src/api/security-sessions.ts",
            "spark-user-web/src/api/my-social-bindings.ts",
            "spark-user-web/src/api/login-log.ts");
    private static final Pattern ADMIN_PATH_LITERAL =
            Pattern.compile("[\"'`](/admin/[A-Za-z0-9/_.${}-]*)[\"'`]");
    /**
     * BFF 依赖的自服务路由（A-24 后 {@code /bff/me/**} → {@code /me/**}）。
     * {@code /bff/session} 会话装配经 {@code /me/info} 增强，路由缺失会复现 2026-09-15 的登录 500。
     */
    private static final Pattern SELF_SERVICE_PATH_LITERAL =
            Pattern.compile("[\"'`](/me/[A-Za-z0-9/_.${}-]*)[\"'`]");
    private static final List<String> CONTROLLER_PACKAGES = Arrays.asList(
            "org.apollo.oauth.administration",
            "org.apollo.oauth.iam",
            "org.apollo.oauth.bootstrap",
            "org.apollo.oauth.interfaces.controller");

    @Test
    void everyAdministrationPathRequiredByTheBffExistsInThisApplication() throws IOException {
        Set<String> routes = administrationRoutes();
        Set<String> requiredPaths = bffReferencedAdministrationPaths();

        assertThat(requiredPaths)
                .as("BFF 主源码里应当能找到具体的 /admin/** 调用路径，若为空说明扫描规则失效")
                .isNotEmpty();

        Set<String> missing = new TreeSet<>();
        for (String path : requiredPaths) {
            if (!matchesAnyRoute(routes, path)) {
                missing.add(path);
            }
        }
        assertThat(missing)
                .as("BFF 依赖的管理面路由必须在授权服务器中存在：缺失通常意味着实现被删除或改名而后端调用方未迁移")
                .isEmpty();
    }

    /**
     * BFF 主源码引用的 /me/** 自服务路由必须存在（A-24 后会话装配与 /bff/me 代理依赖该前缀）。
     *
     * @throws IOException 源码目录不可读时抛出
     */
    @Test
    void everySelfServicePathRequiredByTheBffExistsInThisApplication() throws IOException {
        Set<String> routes = administrationRoutes();
        Path sourceRoot = projectRoot().resolve(BFF_SOURCE_ROOT);
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                Matcher matcher = SELF_SERVICE_PATH_LITERAL.matcher(new String(Files.readAllBytes(file),
                        StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String candidate = matcher.group(1);
                    if (!candidate.endsWith("/") && !matchesAnyRoute(routes, candidate)) {
                        missing.add(file.getFileName() + " -> " + candidate);
                    }
                }
            }
        }
        assertThat(missing)
                .as("BFF 依赖的自服务路由必须在授权服务器中存在：缺失说明 /me 迁移后调用方未同步")
                .isEmpty();
    }

    /**
     * 前端管理面模块引用的管理面路径必须存在。
     *
     * <p>与 BFF 侧同源：管理端点退役或迁移后，前端 API 常量未同步会直接报 404。
     * 除自服务路径外，本测试也覆盖应用管理 API，避免应用详情页继续调用已删除的旧 MFA 管理端。
     * 前端仓库不在同一工作区时跳过。</p>
     *
     * @throws IOException 源码不可读时抛出
     */
    @Test
    void everyAdministrationPathUsedByFrontendAdministrationModulesExists() throws IOException {
        Path workspaceRoot = projectRoot().getParent();
        Assumptions.assumeTrue(workspaceRoot != null
                        && Files.isDirectory(workspaceRoot.resolve("spark-user-web/src/api")),
                "前端仓库不在当前工作区，跳过前端管理面路径契约校验");

        Set<String> routes = administrationRoutes();
        Set<String> missing = new TreeSet<>();
        for (String module : SPA_ADMINISTRATION_API_MODULES) {
            Path file = workspaceRoot.resolve(module);
            Assumptions.assumeTrue(Files.isRegularFile(file), "前端管理面模块缺失: " + module);
            String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            for (Pattern pattern : java.util.Arrays.asList(ADMIN_PATH_LITERAL, SELF_SERVICE_PATH_LITERAL)) {
                Matcher matcher = pattern.matcher(source);
                while (matcher.find()) {
                    String candidate = matcher.group(1);
                    if (candidate.endsWith("/") || !matchesAnyRoute(routes, candidate)) {
                        missing.add(module + " -> " + candidate);
                    }
                }
            }
        }
        assertThat(missing)
                .as("前端管理面/自服务模块引用的路径必须在授权服务器中存在：缺失说明路由迁移后前端未同步")
                .isEmpty();
    }

    @Test
    void identityLevelSelfServiceRoutesRemainUnderThePersonalPrefix() {
        // 过渡期（U3 双前缀）：自服务控制器同时映射 /me（目标态，独立边界）与 /admin/personal
        // （过渡别名，仍走 admin 边界）。U5 删除别名后本断言收窄为仅 /me。
        Set<String> personalBaseRoutes = new LinkedHashSet<>();
        Set<String> selfServiceBaseRoutes = new LinkedHashSet<>();
        for (Class<?> controller : controllerClasses()) {
            RequestMapping mapping = AnnotationUtils.findAnnotation(controller, RequestMapping.class);
            if (mapping == null || mapping.value().length == 0) {
                continue;
            }
            for (String value : mapping.value()) {
                String baseRoute = normalize(value);
                if (baseRoute.startsWith("/admin/personal")) {
                    personalBaseRoutes.add(baseRoute);
                }
                if (baseRoute.equals("/me") || baseRoute.startsWith("/me/")) {
                    selfServiceBaseRoutes.add(baseRoute);
                }
            }
        }

        // 身份级自服务（忽略前端选择的租户上下文）必须同时在两个前缀下完整存在；
        // 控制器被删除或单边漏映射时这里会失败，而不是等到运行时 404。
        assertThat(personalBaseRoutes)
                .as("身份级自服务控制器必须保留在 /admin/personal 下（过渡别名，BFF 会话装配在 U4 前依赖该前缀）")
                .containsExactlyInAnyOrder("/admin/personal", "/admin/personal/contact", "/admin/personal/password",
                        "/admin/personal/login-logs", "/admin/personal/avatar", "/admin/personal/social-bindings",
                        "/admin/personal/passkeys", "/admin/personal/verification-credentials");
        assertThat(selfServiceBaseRoutes)
                .as("身份级自服务控制器必须同时映射 /me 目标前缀（A-24 双前缀一个版本）")
                .containsExactlyInAnyOrder("/me", "/me/contact", "/me/password",
                        "/me/login-logs", "/me/avatar", "/me/social-bindings",
                        "/me/passkeys", "/me/verification-credentials");
        assertThat(administrationRoutes()).noneMatch(path -> path.startsWith("/admin/setting")
                || path.startsWith("/admin/authentication/passkeys")
                || path.startsWith("/admin/authentication/verification-credentials"));
    }

    /**
     * 扫描本应用全部控制器路由（类基础路径 + 方法路径）。
     *
     * @return 规范化后的路由集合
     */
    private static Set<String> administrationRoutes() {
        Set<String> routes = new LinkedHashSet<>();
        for (Class<?> controller : controllerClasses()) {
            RequestMapping classMapping = AnnotationUtils.findAnnotation(controller, RequestMapping.class);
            if (classMapping == null || classMapping.value().length == 0) {
                continue;
            }
            // 双映射控制器（如 /me 与 /admin/personal 过渡别名）的每个基础路径都要参与匹配
            for (String baseValue : classMapping.value()) {
                String baseRoute = normalize(baseValue);
                if (!baseRoute.isEmpty()) {
                    routes.add(baseRoute);
                }
                for (Method method : controller.getDeclaredMethods()) {
                    for (String methodPath : methodPaths(method)) {
                        routes.add(normalize(baseRoute + methodPath));
                    }
                }
            }
        }
        return routes;
    }

    /**
     * 读取方法级映射注解的路径。
     *
     * @param method 控制器方法
     * @return 路径数组；无映射时为空集合
     */
    private static Set<String> methodPaths(Method method) {
        Set<String> paths = new LinkedHashSet<>();
        collectPaths(method, GetMapping.class, paths);
        collectPaths(method, PostMapping.class, paths);
        collectPaths(method, PutMapping.class, paths);
        collectPaths(method, DeleteMapping.class, paths);
        collectPaths(method, PatchMapping.class, paths);
        return paths;
    }

    private static <A extends Annotation> void collectPaths(Method method, Class<A> annotationType,
                                                            Set<String> paths) {
        A annotation = AnnotationUtils.findAnnotation(method, annotationType);
        if (annotation == null) {
            return;
        }
        String[] values = AnnotationUtils.getValue(annotation, "value") instanceof String[]
                ? (String[]) AnnotationUtils.getValue(annotation, "value") : new String[0];
        if (values.length == 0) {
            paths.add("");
            return;
        }
        paths.addAll(Arrays.asList(values));
    }

    /**
     * 扫描 BFF 主源码中的管理面路径字面量。
     *
     * <p>只接受具体路径：排除 {@code "/admin/"} 这类前缀判断常量（以 {@code /} 结尾）。</p>
     *
     * @return 具体路径集合
     * @throws IOException 源码目录不可读时抛出
     */
    private static Set<String> bffReferencedAdministrationPaths() throws IOException {
        Path sourceRoot = projectRoot().resolve(BFF_SOURCE_ROOT);
        assertThat(Files.isDirectory(sourceRoot))
                .as("BFF 源码目录必须存在，否则本契约测试失效: %s", sourceRoot)
                .isTrue();

        Set<String> paths = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                Matcher matcher = ADMIN_PATH_LITERAL.matcher(new String(Files.readAllBytes(file),
                        StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String candidate = matcher.group(1);
                    if (!candidate.endsWith("/")) {
                        paths.add(candidate);
                    }
                }
            }
        }
        return paths;
    }

    private static List<Class<?>> controllerClasses() {
        List<Class<?>> controllers = new ArrayList<>();
        ClassLoader classLoader = BffAdministrationPathContractTest.class.getClassLoader();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver(classLoader);
        try {
            for (String candidatePackage : CONTROLLER_PACKAGES) {
                String packagePath = candidatePackage.replace('.', '/');
                for (Resource resource : resolver.getResources("classpath*:" + packagePath + "/**/*.class")) {
                    String className = className(resource, packagePath);
                    if (className == null || className.contains("$")) {
                        continue;
                    }
                    Class<?> candidate = Class.forName(className, false, classLoader);
                    if (candidate.getAnnotation(RestController.class) != null) {
                        controllers.add(candidate);
                    }
                }
            }
        } catch (IOException | ClassNotFoundException exception) {
            throw new IllegalStateException("Cannot scan controllers", exception);
        }
        return controllers;
    }

    /**
     * 从 class 资源解析全限定类名。
     *
     * <p>不用 Spring 的组件扫描：它会跳过带 {@code @Conditional} 的控制器
     * （IAM 侧多数控制器都带 {@code @ConditionalOnProperty}），那样契约测试会漏掉真实路由。</p>
     *
     * @param resource    class 资源
     * @param packagePath 包路径（斜杠分隔）
     * @return 全限定类名；无法解析时返回 null
     */
    private static String className(Resource resource, String packagePath) throws IOException {
        String path = resource.getURL().toString().replace('\\', '/');
        int index = path.indexOf(packagePath + "/");
        if (index < 0 || !path.endsWith(".class")) {
            return null;
        }
        String relative = path.substring(index, path.length() - ".class".length()).replace('/', '.');
        return relative;
    }

    private static String normalize(String route) {
        if (route == null) {
            return "";
        }
        String normalized = route.trim();
        if (!normalized.isEmpty() && !normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    /**
     * 判断给定具体路径是否命中任一控制器路由。
     *
     * <p>路由里的路径变量（{@code {id}}）与前端模板占位（{@code ${id}}）统一按通配处理，
     * 因此只需比较段数与静态段是否一致。</p>
     *
     * @param routes 控制器路由集合
     * @param path   具体调用路径
     * @return 命中时返回 true
     */
    private static boolean matchesAnyRoute(Set<String> routes, String path) {
        String candidate = normalize(path);
        for (String route : routes) {
            if (segmentMatch(normalize(route), candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean segmentMatch(String route, String candidate) {
        String[] routeSegments = route.split("/");
        String[] candidateSegments = candidate.split("/");
        if (routeSegments.length != candidateSegments.length) {
            return false;
        }
        for (int index = 0; index < routeSegments.length; index++) {
            String routeSegment = routeSegments[index];
            String candidateSegment = candidateSegments[index];
            if (isPathVariable(routeSegment) || isPathVariable(candidateSegment)) {
                continue;
            }
            if (!routeSegment.equals(candidateSegment)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPathVariable(String segment) {
        return (segment.startsWith("{") && segment.endsWith("}"))
                || segment.contains("${");
    }

    private static Path projectRoot() {
        try {
            Path testClasses = Paths.get(BffAdministrationPathContractTest.class
                            .getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath().normalize();
            return testClasses.getParent().getParent().getParent();
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve project root", exception);
        }
    }
}
