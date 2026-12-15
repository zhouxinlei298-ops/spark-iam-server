package com.github.sparkzxl.oauth.architecture;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Administration Dubbo 运行时前提守卫测试（provider 侧）。
 *
 * <p>SDK 不提供 Dubbo 运行时：上下文传播（{@code RequestContextFilter}）与错误码附件
 * （{@code ExceptionEnhancedFilter}）都由宿主引入的运行时提供。运行时换版本、换 starter 或 SPI 资源缺失时，
 * 传播与错误码会静默失效，因此这里把两个 SPI 扩展的存在固化成构建期契约。对端的同一约束见
 * {@code 工作区文档库 docs/spark-iam-server/deploy/01-administration-sdk-runtime-contract.md}。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationDubboRuntimeContractTest {

    private static final String FILTER_SPI_RESOURCE = "META-INF/dubbo/org.apache.dubbo.rpc.Filter";

    private static final String CONTEXT_PROPAGATION_FILTER =
            "com.github.sparkzxl.dubbo.filter.RequestContextFilter";

    private static final String ERROR_CODE_FILTER =
            "com.github.sparkzxl.dubbo.filter.ExceptionEnhancedFilter";

    @Test
    void dubboRuntimeExposesContextPropagationAndErrorCodeFilters() throws IOException {
        Set<String> declaredFilters = declaredDubboFilters();

        Assertions.assertTrue(declaredFilters.contains(CONTEXT_PROPAGATION_FILTER),
                "host runtime must provide the Dubbo context propagation filter, declared=" + declaredFilters);
        Assertions.assertTrue(declaredFilters.contains(ERROR_CODE_FILTER),
                "host runtime must provide the Dubbo error-code attachment filter, declared=" + declaredFilters);
    }

    private static Set<String> declaredDubboFilters() throws IOException {
        Enumeration<URL> resources = AdministrationDubboRuntimeContractTest.class.getClassLoader()
                .getResources(FILTER_SPI_RESOURCE);
        Set<String> filters = new LinkedHashSet<>();
        for (URL resource : Collections.list(resources)) {
            try (InputStream stream = resource.openStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int separator = line.indexOf('=');
                    if (separator > -1) {
                        filters.add(line.substring(separator + 1).trim());
                    }
                }
            }
        }
        Assertions.assertFalse(filters.isEmpty(),
                "no Dubbo filter SPI resource found on the classpath: " + FILTER_SPI_RESOURCE);
        return filters;
    }
}
