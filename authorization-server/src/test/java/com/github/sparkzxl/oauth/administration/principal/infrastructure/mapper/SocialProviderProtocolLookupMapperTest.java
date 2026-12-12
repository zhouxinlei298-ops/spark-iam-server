package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 社交提供方协议LookupMapper测试。
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
class SocialProviderProtocolLookupMapperTest {

    /**
     * {@code sys_social_provider_config} 带 {@code tenant_id} 且不在 ignore-table，
     * 协议查询继续使用方法级豁免（显式谓词或按公开 ID 的平台级查找）。
     */
    @Test
    void socialProviderConfigProtocolLookupsKeepMethodLevelIgnore() throws NoSuchMethodException {
        assertTenantLineIgnored(SocialProviderConfigMapper.class, "findEnabledByPublicIdForProtocol", String.class);
        assertTenantLineIgnored(SocialProviderConfigMapper.class, "listEnabledByTenantIdForProtocol", String.class);
    }

    /**
     * {@code SocialProviderMapper} 的协议查询依赖表级豁免：{@code sys_social_provider}
     * 无 {@code tenant_id} 列，登记在 {@code bootstrap-mybatis.yaml} 的 ignore-table 中，
     * Mapper 不再声明方法级 {@code @InterceptorIgnore}（2026-12-12 口径，机制收口到表级登记）。
     */
    @Test
    void socialProviderTableIsRegisteredAsIgnoreTable() throws IOException {
        assertThat(readIgnoreTables()).as("sys_social_provider 必须保持表级豁免登记").contains("sys_social_provider");
    }

    private void assertTenantLineIgnored(Class<?> mapperType, String methodName, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        Method method = mapperType.getMethod(methodName, parameterTypes);
        InterceptorIgnore interceptorIgnore = method.getAnnotation(InterceptorIgnore.class);
        assertThat(interceptorIgnore).isNotNull();
        assertEquals("true", interceptorIgnore.tenantLine());
    }

    private static Set<String> readIgnoreTables() throws IOException {
        Path yaml = Paths.get("src/main/resources/config/bootstrap-mybatis.yaml");
        assertThat(Files.isRegularFile(yaml)).as("bootstrap-mybatis.yaml 必须存在").isTrue();
        Set<String> tables = new LinkedHashSet<>();
        boolean inIgnoreTable = false;
        for (String line : Files.readAllLines(yaml, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("ignore-table:")) {
                inIgnoreTable = true;
                continue;
            }
            if (inIgnoreTable) {
                if (trimmed.startsWith("- ")) {
                    tables.add(trimmed.substring(2).trim());
                } else if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    break;
                }
            }
        }
        assertThat(tables).as("ignore-table 清单解析不得为空（yaml 位置或格式漂移）").isNotEmpty();
        return tables;
    }
}
