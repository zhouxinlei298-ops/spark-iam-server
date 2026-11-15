package com.github.sparkzxl.oauth.architecture;

import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Set;
import java.util.TreeSet;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantScopedTableRegistry;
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

    @Test
    void registryCoversEveryLiveEntityOwnedByATenant() {
        TenantScopedTableRegistry registry = new TenantScopedTableRegistry();
        Set<String> actualTables = tenantIdAnnotatedTables();

        // 注册表允许包含仍带 tenant_id 但暂无 Entity 的存量表；活实体表必须全部被覆盖。
        assertFalse(actualTables.isEmpty());
        Set<String> coveredLiveTables = new TreeSet<>(registry.getTenantScopedTables());
        coveredLiveTables.retainAll(actualTables);
        assertEquals(new TreeSet<>(actualTables), coveredLiveTables);
        assertFalse(registry.getTenantScopedTables().contains("sys_sms_record"));
        assertFalse(registry.getTenantScopedTables().contains("sys_work_order_template"));
        assertFalse(registry.getTenantScopedTables().contains("sys_work_order_template_field"));
    }

    private Set<String> tenantIdAnnotatedTables() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(TableName.class));
        Set<String> tables = new TreeSet<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents("com.github.sparkzxl.oauth")) {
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
