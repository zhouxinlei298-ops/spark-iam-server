package org.apollo.oauth.architecture;

import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Set;
import java.util.TreeSet;
import org.apollo.oauth.administration.platform.application.service.TenantScopedTableRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 租户ScopedTable注册表Architecture测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class TenantScopedTableRegistryArchitectureTest {

    private static final String RETIRED_BINHUB_TABLE = "sys_third_login_user";

    @Test
    void registryCoversEveryLiveEntityOwnedByATenant() {
        TenantScopedTableRegistry registry = new TenantScopedTableRegistry();
        Set<String> actualTables = tenantIdAnnotatedTables();
        actualTables.remove(RETIRED_BINHUB_TABLE);

        assertEquals(new TreeSet<>(registry.getTenantScopedTables()), actualTables);
        assertFalse(registry.getTenantScopedTables().contains("sys_sms_record"));
        assertFalse(registry.getTenantScopedTables().contains("sys_work_order_template"));
        assertFalse(registry.getTenantScopedTables().contains("sys_work_order_template_field"));
    }

    private Set<String> tenantIdAnnotatedTables() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(TableName.class));
        Set<String> tables = new TreeSet<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents("org.apollo.oauth")) {
            Class<?> type = ClassUtils.resolveClassName(candidate.getBeanClassName(), getClass().getClassLoader());
            TableName tableName = AnnotationUtils.findAnnotation(type, TableName.class);
            if (tableName == null || tableName.value().isEmpty()) {
                continue;
            }
            try {
                type.getDeclaredField("tenantId");
                tables.add(tableName.value());
            } catch (NoSuchFieldException ignored) {
                // 没有直接 tenant_id 列的表按设计不在此注册。
            }
        }
        return tables;
    }
}
