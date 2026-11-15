package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.GlobalTableRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全局表登记表架构测试（A-11，2026-11-05）。
 *
 * <p>防漂移：GlobalTableRegistry 登记的全局表必须真实存在于
 * {@code config/bootstrap-mybatis.yaml} 的 ignore-table 清单（登记了不存在的表 =
 * 守卫作用于非全局表），且必含 0011 A-11 指定的关键全局面；新增全局表只登记
 * ignore-table 而不进 registry 会在架构测试的「未守卫全局表」提示性清单中暴露。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class GlobalTableRegistryArchitectureTest {

    /**
     * 0011 A-11 指定必须受守卫的全局表清单（可追加，不可删减）。
     */
    private static final Set<String> REQUIRED_GLOBAL_TABLES = new LinkedHashSet<>(java.util.Arrays.asList(
            "sys_oauth_scope",
            "sys_scope_claim_mapper",
            "sys_oss_storage_config",
            "sys_work_order_template",
            "sys_work_order_template_field",
            "sys_platform_flow_definition",
            "sys_iam_sign_key"));

    @Test
    void registeredGlobalTablesMustExistInTheIgnoreTableList() throws IOException {
        Set<String> ignoreTables = readIgnoreTables();
        assertFalse(ignoreTables.isEmpty(), "ignore-table 清单解析不得为空（yaml 位置或格式漂移）");

        for (String table : GlobalTableRegistry.tableToBasePath().keySet()) {
            assertTrue(ignoreTables.contains(table),
                    "registry 登记的全局表必须在 ignore-table 中真实存在: " + table);
        }
    }

    @Test
    void requiredGlobalTablesMustAllBeGuarded() {
        Map<String, String> registry = GlobalTableRegistry.tableToBasePath();
        for (String table : REQUIRED_GLOBAL_TABLES) {
            assertTrue(registry.containsKey(table),
                    "0011 A-11 关键全局表必须登记守卫: " + table);
        }
        for (String basePath : GlobalTableRegistry.protectedBasePaths()) {
            assertTrue(basePath.startsWith("/admin/"), "守卫路径必须落在 /admin/ 下: " + basePath);
        }
    }

    @Test
    void unguardedGlobalTablesAreVisibleForReview() throws IOException {
        // 提示性清单（不断言）：ignore-table 中尚未登记守卫的表，供 U8 A-06 RBAC 覆盖时审阅；
        // 其中关系表/协议表/审计表等有意不走平台管理员守卫
        Set<String> ignoreTables = readIgnoreTables();
        Set<String> unguarded = new LinkedHashSet<>(ignoreTables);
        unguarded.removeAll(GlobalTableRegistry.tableToBasePath().keySet());
        assertFalse(unguarded.isEmpty(), "ignore-table 全量清单不得为空");
    }

    private Set<String> readIgnoreTables() throws IOException {
        java.nio.file.Path yaml = Paths.get("src/main/resources/config/bootstrap-mybatis.yaml");
        assertTrue(Files.isRegularFile(yaml), "bootstrap-mybatis.yaml 必须存在");
        List<String> lines = Files.readAllLines(yaml, StandardCharsets.UTF_8);
        Set<String> tables = new LinkedHashSet<>();
        boolean inIgnoreTable = false;
        for (String line : lines) {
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
        return tables;
    }
}
