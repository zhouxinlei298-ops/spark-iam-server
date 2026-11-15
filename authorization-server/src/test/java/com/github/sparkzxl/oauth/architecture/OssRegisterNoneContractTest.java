package com.github.sparkzxl.oauth.architecture;

import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotationUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 托管部署（{@code oss.register: none}）的消费侧边界：宿主只用框架装配的工厂，不另建第二套，
 * 且所用框架快照必须真的提供 {@code RegisterMode.NONE} 与拒绝型 provider。
 *
 * <p>这两条分别对应方案 A 的硬约束：配置改为 {@code none} 前依赖必须已升级（否则枚举绑定直接启动失败），
 * 以及宿主不得复制框架装配逻辑（方案 B 只能作为过渡且不得与本形态长期共存）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-16
 */
class OssRegisterNoneContractTest {

    @Test
    void frameworkSnapshotProvidesRegisterModeNoneAndRejectingProvider() throws Exception {
        Class<?> registerMode = Class.forName("com.github.sparkzxl.oss.enums.RegisterMode");
        Object[] constants = registerMode.getEnumConstants();
        assertNotNull(constants);
        assertTrue(Arrays.stream(constants).anyMatch(constant -> "NONE".equals(constant.toString())),
                "framework RegisterMode must expose NONE before any deployment switches to oss.register: none");

        Class<?> rejectingProvider =
                Class.forName("com.github.sparkzxl.oss.provider.RejectingOssConfigProvider");
        Method load = rejectingProvider.getMethod("load", String.class);
        assertEquals("com.github.sparkzxl.oss.properties.Configuration", load.getReturnType().getName());
        String rejectionMessage = String.valueOf(rejectingProvider.getField("REJECTION_MESSAGE").get(null));
        assertTrue(!rejectionMessage.isEmpty() && rejectionMessage.length() < 200,
                "rejection message must be present and must not carry target or credential detail");
    }

    @Test
    void hostDoesNotDeclareASecondOssExecutorFactoryContextBean() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((metadataReader, metadataReaderFactory) -> true);

        Set<String> offenders = new LinkedHashSet<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.github.sparkzxl.oauth")) {
            String className = definition.getBeanClassName();
            if (className == null) {
                continue;
            }
            Class<?> type;
            try {
                type = Class.forName(className, false, getClass().getClassLoader());
            } catch (Throwable ignored) {
                continue;
            }
            for (Method method : type.getDeclaredMethods()) {
                if (AnnotationUtils.findAnnotation(method, Bean.class) == null) {
                    continue;
                }
                if (OssExecutorFactoryContext.class.equals(method.getReturnType())) {
                    offenders.add(type.getName() + "#" + method.getName());
                }
            }
        }
        assertEquals(Collections.emptySet(), offenders,
                "host must consume the framework-assembled OssExecutorFactoryContext, not build a second one");
    }
}
