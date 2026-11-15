package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Step-up 反向门禁（A-07，2026-11-05）。
 *
 * <p>全部 {@code /admin/**} 的<b>写方法</b>（POST/PUT/PATCH/DELETE 且路径末端动作非
 * 查询前缀——0011 教训：{@code POST /page} 是读语义）必须满足其一：</p>
 * <ul>
 * <li>标注 {@code @SensitiveOperationGuarded}；</li>
 * <li>登记在豁免清单 {@code stepup-exemptions.tsv}（全限定方法 \t 理由 \t owner）。</li>
 * </ul>
 *
 * <p>豁免清单只减不增：新增写端点要么接 step-up（推荐），要么显式登记理由与 owner
 * 并列入 051 矩阵分级待办。查询动作（page、list、get 前缀、tree、count、export、
 * routers、by 前缀等）属读语义，不在本门禁范围（读授权由 console resource/scope 承载）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class SensitiveOperationReverseCoverageArchTest {

    private static final List<String> CONTROLLER_PACKAGES = Arrays.asList(
            "com.github.sparkzxl.oauth.administration",
            "com.github.sparkzxl.oauth.iam",
            "com.github.sparkzxl.oauth.interfaces.controller");

    private static final Set<String> READ_ACTION_PREFIXES = new LinkedHashSet<>(Arrays.asList(
            "get", "list", "query", "find", "search", "page", "tree", "count", "export", "routers", "by"));

    private static final Path EXEMPTION_FILE = Paths.get(
            "src/test/resources/architecture/domain-consolidation/stepup-exemptions.tsv");

    @Test
    void everyAdminWriteMethodMustBeGuardedOrExempted() throws IOException {
        Set<String> exempted = readExemptions();
        List<String> violations = new ArrayList<>();
        for (Class<?> controller : BffAdministrationPathContractTest.controllerClasses()) {
            RequestMapping classMapping = AnnotationUtils.findAnnotation(controller, RequestMapping.class);
            if (classMapping == null || classMapping.value().length == 0) {
                continue;
            }
            String basePath = classMapping.value()[0];
            if (!basePath.startsWith("/admin/")) {
                continue;
            }
            for (Method method : controller.getDeclaredMethods()) {
                if (!isWriteMethod(method)) {
                    continue;
                }
                if (isQueryAction(method, methodPaths(method))) {
                    continue;
                }
                if (AnnotationUtils.findAnnotation(method, com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded.class) != null) {
                    continue;
                }
                String fullName = controller.getName() + "#" + method.getName();
                if (!exempted.contains(fullName)) {
                    violations.add(fullName);
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "未接 step-up 且未登记豁免的 /admin/** 写方法（新增端点必须接守卫或登记豁免）:\n        "
                        + String.join("\n        ", violations));
    }

    private boolean isWriteMethod(Method method) {
        if (AnnotationUtils.findAnnotation(method, PostMapping.class) != null
                || AnnotationUtils.findAnnotation(method, PutMapping.class) != null
                || AnnotationUtils.findAnnotation(method, PatchMapping.class) != null
                || AnnotationUtils.findAnnotation(method, DeleteMapping.class) != null) {
            return true;
        }
        RequestMapping mapping = AnnotationUtils.findAnnotation(method, RequestMapping.class);
        if (mapping == null || mapping.method().length == 0) {
            return false;
        }
        return Arrays.stream(mapping.method()).anyMatch(m -> {
            String name = m.name().toUpperCase(Locale.ROOT);
            return name.equals("POST") || name.equals("PUT") || name.equals("PATCH") || name.equals("DELETE");
        });
    }

    private boolean isQueryAction(Method method, Set<String> paths) {
        for (String path : paths) {
            String segment = path.contains("/")
                    ? path.substring(path.lastIndexOf('/') + 1) : path;
            String normalized = segment.toLowerCase(Locale.ROOT);
            for (String prefix : READ_ACTION_PREFIXES) {
                if (normalized.startsWith(prefix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private Set<String> methodPaths(Method method) {
        Set<String> paths = new LinkedHashSet<>();
        collectPaths(method, PostMapping.class, paths);
        collectPaths(method, PutMapping.class, paths);
        collectPaths(method, PatchMapping.class, paths);
        collectPaths(method, DeleteMapping.class, paths);
        collectPaths(method, RequestMapping.class, paths);
        return paths;
    }

    private <A extends Annotation> void collectPaths(Method method, Class<A> type, Set<String> paths) {
        A annotation = AnnotationUtils.findAnnotation(method, type);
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

    private Set<String> readExemptions() throws IOException {
        Set<String> result = new TreeSet<>();
        if (!Files.isRegularFile(EXEMPTION_FILE)) {
            return result;
        }
        for (String line : Files.readAllLines(EXEMPTION_FILE, StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().isEmpty()) {
                continue;
            }
            String[] fields = line.split("\\t");
            assertTrue(fields.length >= 3 && !fields[1].trim().isEmpty() && !fields[2].trim().isEmpty(),
                    "豁免条目必须含理由与 owner: " + line);
            result.add(fields[0].trim());
        }
        return result;
    }
}
