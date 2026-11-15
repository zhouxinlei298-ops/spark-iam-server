package com.github.sparkzxl.oauth.architecture;

import com.github.sparkzxl.core.support.ExceptionCodeResolver;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.oauth.administration.shared.interfaces.dubbo.AdministrationExceptionErrorCodeRegistrar;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 契约异常错误码注册守卫测试。
 *
 * <p>Dubbo 错误码解析按精确类匹配：新增一个具体契约异常却忘记注册时，它在 Dubbo 线上会被兜底成
 * {@code C0110}，消费方再也拿不到 {@code ADMN_*}。本测试直接扫描 {@code administration-api} 契约源码，
 * 对每个具体异常实例断言"解析结果就是它自身携带的错误码"，把这种漂移锁死在构建期。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationExceptionCodeRegistrationGuardTest {

    private static final Pattern CLASS_DECLARATION =
            Pattern.compile("(?m)^[ \\t]*((?:public\\s+|protected\\s+|private\\s+|static\\s+|final\\s+"
                    + "|abstract\\s+|strictfp\\s+)*)class\\s+(\\w+)\\s+extends\\s+(\\w+)");

    private static final String ROOT_EXCEPTION = "AdministrationException";

    private static final String ERROR_CODE_PREFIX = "ADMN_";

    private static final String ABSTRACT_MODIFIER = "abstract";

    private static final Path CONTRACT_SHARED_SOURCE = resolveContractSharedSource();

    @BeforeAll
    static void registerResolvers() {
        AdministrationExceptionErrorCodeRegistrar.registerAll();
    }

    @Test
    void everyConcreteContractExceptionIsRegistered() throws IOException {
        Set<Class<?>> concreteTypes = concreteContractExceptions();

        Assertions.assertFalse(concreteTypes.isEmpty(), "contract exception family must not be empty");
        Set<Class<?>> unregistered = new LinkedHashSet<>(concreteTypes);
        unregistered.removeAll(AdministrationExceptionErrorCodeRegistrar.registeredTypes());
        Assertions.assertTrue(unregistered.isEmpty(),
                "new concrete AdministrationException subclasses must be registered in "
                        + "AdministrationExceptionErrorCodeRegistrar: " + unregistered);
    }

    @Test
    void everyConcreteContractExceptionCarriesItsOwnErrorCodeOverTheRpcBoundary() throws IOException {
        for (Class<?> type : concreteContractExceptions()) {
            AdministrationException exception = instantiate(type);
            ExceptionCodeResolver.ResolvedError resolved = ExceptionCodeResolver.resolve(exception);
            Assertions.assertEquals(exception.errorCode(), resolved.errorCode(),
                    type.getName() + " must keep its stable error code on the Dubbo line");
            Assertions.assertTrue(resolved.errorCode().startsWith(ERROR_CODE_PREFIX),
                    type.getName() + " must resolve to an ADMN_ code, actual=" + resolved.errorCode());
        }
    }

    /**
     * 解析契约源码，收集全部具体（非抽象）契约异常类型。
     *
     * @return 具体契约异常类型集合
     */
    private static Set<Class<?>> concreteContractExceptions() throws IOException {
        Map<String, String> parents = new LinkedHashMap<>();
        Set<String> abstractTypes = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(CONTRACT_SHARED_SOURCE)) {
            for (Path path : (Iterable<Path>) files.filter(value -> value.toString().endsWith(".java"))::iterator) {
                collectDeclarations(read(path), parents, abstractTypes);
            }
        }
        Set<String> family = new LinkedHashSet<>();
        family.add(ROOT_EXCEPTION);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, String> entry : parents.entrySet()) {
                if (!family.contains(entry.getKey()) && family.contains(entry.getValue())) {
                    family.add(entry.getKey());
                    changed = true;
                }
            }
        }
        Set<Class<?>> concreteTypes = new LinkedHashSet<>();
        for (String name : family) {
            if (!abstractTypes.contains(name)) {
                concreteTypes.add(load(name));
            }
        }
        return concreteTypes;
    }

    private static void collectDeclarations(String content, Map<String, String> parents, Set<String> abstractTypes) {
        Matcher matcher = CLASS_DECLARATION.matcher(content);
        while (matcher.find()) {
            String name = matcher.group(2);
            parents.put(name, matcher.group(3));
            if (matcher.group(1).contains(ABSTRACT_MODIFIER)) {
                abstractTypes.add(name);
            }
        }
    }

    private static AdministrationException instantiate(Class<?> type) {
        try {
            return (AdministrationException) type.getConstructor(String.class).newInstance("guard-probe");
        } catch (ReflectiveOperationException subtypeProbe) {
            // 错误处理轻量化 P1 合并后，基类以 (错误码分类, 消息) 构造，子类保留单 String 构造。
            // 枚举分类经反射获取：非适配器测试对 administration-api 的引用债务只减不增。
            try {
                Class<?> errorCodeType = Class.forName(AdministrationException.class.getName()
                        .replace("AdministrationException", "AdministrationErrorCode"));
                Object code = errorCodeType.getField("CONFLICT").get(null);
                return (AdministrationException) type
                        .getConstructor(errorCodeType, String.class)
                        .newInstance(code, "guard-probe");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("contract exception " + type.getName()
                        + " must keep a single-String or (code, message) constructor", exception);
            }
        }
    }

    private static Class<?> load(String simpleName) {
        try {
            return Class.forName(AdministrationException.class.getPackage().getName() + "." + simpleName);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("cannot load contract exception " + simpleName, exception);
        }
    }

    private static String read(Path path) {
        try {
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("cannot read contract source " + path, exception);
        }
    }

    private static Path resolveContractSharedSource() {
        try {
            Path testClasses = Paths.get(AdministrationExceptionCodeRegistrationGuardTest.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            return moduleRoot.getParent().resolve(
                    "integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/shared/error");
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve architecture test module root", exception);
        }
    }
}
