package org.apollo.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * Flow 结果边 action 列退役 SQL 契约测试
 * </p>
 *
 * <p>0036 两个方言必须同批交付、必须带引用预检/取值评审/后验；历史迁移 0004/0005/0027
 * 必须保持冻结（列定义与旧摘要只能由 0036 与一次性重算入口收敛，不能回改历史脚本）。
 * 这些约束由本测试固定，避免两方言或历史记录在一次"顺手修复"中漂移。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
class FlowEdgeActionRetirementSqlContractTest {

    private static final String[] DATABASES = {"mysql", "kingbase"};

    /**
     * 0005/0027 在 action 列退役前固化的历史摘要，历史脚本必须原样保留。
     */
    private static final String[] FROZEN_SEED_HASHES = {
            "8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6",
            "8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d",
            "f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec"};

    @Test
    void bothDialectsDropTheMirrorColumnWithReferencePrechecksAndPostcheck() throws IOException {
        for (String database : DATABASES) {
            String script = migration(database, "0036-flow-edge-drop-action-" + database + ".sql");

            assertThat(script)
                    .as("%s 0036 必须删除两张边表的 action 列", database)
                    .contains("sys_platform_flow_edge")
                    .contains("tenant_flow_edge")
                    .contains("DROP COLUMN")
                    .contains("action");
            assertThat(script)
                    .as("%s 0036 必须包含视图/触发器/生成列的引用预检", database)
                    .contains(viewReferenceAssertion(database))
                    .contains("information_schema.triggers")
                    .contains("PRECHECK_FAILED");
            assertThat(script)
                    .as("%s 0036 必须包含已知写入方取值评审", database)
                    .contains("action_value_review")
                    .contains("'CONTINUE', 'TERMINATE', 'NEXT', 'WAIT'");
            assertThat(script)
                    .as("%s 0036 必须包含后验", database)
                    .contains("POSTCHECK_FAILED");
            assertThat(script)
                    .as("%s 0036 必须写明与一次性摘要重算同批的门禁", database)
                    .contains("content-hashes:recalculate")
                    .contains("content_hash");
        }
    }

    @Test
    void historicalMigrationsStayFrozen() throws IOException {
        for (String database : DATABASES) {
            String structure = migration(database, "0004-flow-management-" + database + ".sql");
            assertThat(structure)
                    .as("%s 0004 必须保留 action 列定义（删除点只能是 0036）", database)
                    .contains("action")
                    .contains("sys_platform_flow_edge")
                    .contains("tenant_flow_edge");

            StringBuilder seeds = new StringBuilder();
            for (String file : new String[]{"0005-flow-management-default-data-" + database + ".sql",
                    "0025-flow-default-group-seed-" + database + ".sql",
                    "0027-flow-browser-authentication-seed-" + database + ".sql"}) {
                seeds.append(migration(database, file));
            }
            for (String frozenHash : FROZEN_SEED_HASHES) {
                assertThat(seeds.toString())
                        .as("%s 历史种子迁移必须保留 action 退役前的固化摘要 %s", database, frozenHash)
                        .contains(frozenHash);
            }
        }
    }

    private static String migration(String database, String fileName) throws IOException {
        return new String(Files.readAllBytes(projectRoot()
                .resolve("scripts/sql/spark-iam-migration").resolve(database).resolve(fileName)),
                StandardCharsets.UTF_8);
    }

    /**
     * MySQL 5.7 没有 {@code information_schema.view_table_usage}，因此 0036 用视图定义文本
     * 做保守预检；Kingbase 继续使用标准视图依赖表。
     */
    private static String viewReferenceAssertion(String database) {
        return "mysql".equals(database)
                ? "information_schema.VIEWS.VIEW_DEFINITION"
                : "information_schema.view_table_usage";
    }

    /**
     * 阶段 2 之后实体不得再映射已删除的 edge.action 列，否则运行期 SQL 会引用不存在的列。
     */
    @Test
    void edgeEntitiesNoLongerMapTheRetiredActionColumn() throws IOException {
        for (String entity : new String[]{"PlatformFlowEdge", "TenantFlowEdge"}) {
            String source = new String(Files.readAllBytes(Paths.get(
                    "src/main/java/org/apollo/oauth/administration/platform/infrastructure/entity/"
                            + entity + ".java")), StandardCharsets.UTF_8);
            assertThat(source)
                    .as("%s 不得再声明 action 字段（0036 已删列）", entity)
                    .doesNotContain("private String action;");
        }
    }

    private static Path projectRoot() {
        return Paths.get("..").toAbsolutePath().normalize();
    }
}
