package org.apollo.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.ConditionEvaluatorEnum;
import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowGroup;
import com.github.sparkzxl.iam.flow.FlowGroupType;
import com.github.sparkzxl.iam.flow.FlowTaskContracts;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowGatewayType;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.FlowTaskDescriptor;
import com.github.sparkzxl.iam.flow.task.ConditionEvaluator;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskContract;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.FlowTaskResult;
import com.github.sparkzxl.iam.flow.validation.FlowTopologyValidator;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 0025 之后的平台默认 Flow 组种子契约。
 *
 * <p>默认浏览器流程的"是否需要附加验证"条件挂在显式 {@code secondary-verification}
 * 组上（决策 10），执行行 1002 因此是 {@code REQUIRED} 且不带条件评估器。组表由
 * {@code 0024} 创建，0005 是更早的迁移，无法写入组行，所以组种子与条件迁移必须落在
 * 后续迁移 {@code 0025}；本测试固定该迁移的规范化摘要与框架组校验结果，防止 SQL 与
 * Java 摘要漂移。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
class FlowDefaultGroupSeedTest {

    /**
     * 0025 迁移文件里固化的历史摘要（{@code action} 列退役前算法）。
     *
     * <p>历史迁移文件不随本次退役改写；该值只用于校验 SQL 与历史记录一致。</p>
     */
    private static final String BROWSER_GROUP_SEED_HASH_LEGACY =
            "8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d";
    /**
     * 0027 迁移文件里固化的历史摘要（{@code action} 列退役前算法，默认图含 authentication）。
     */
    private static final String BROWSER_AUTH_SEED_HASH_LEGACY =
            "f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec";
    /**
     * 0025 之后 browser-default(101) 在 {@code action} 退役后算法下的规范化内容摘要。
     *
     * <p>库中 content_hash 由 {@code FlowContentHashRecalculationService} 的一次性入口收敛到此值。</p>
     */
    private static final String BROWSER_GROUP_SEED_HASH =
            "5966312509f893434c3f6cef7edab67942f37744162b71f9526a8b2460de6552";
    /**
     * 0027 之后 browser-default(101) 在 {@code action} 退役后算法下的规范化内容摘要。
     */
    private static final String BROWSER_AUTH_SEED_HASH =
            "8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd";
    private static final String CONDITION_ID = ConditionEvaluatorEnum.VERIFICATION_CONDITION.value();
    private static final String GROUP_KEY = "secondary-verification";

    @Test
    void defaultBrowserGroupSeedMatchesContentHash() {
        String actualHash = new FlowContentHashCalculator().calculate("browser", "浏览器登录",
                "授权服务器默认浏览器登录流程", browserExecutions(), browserEdges(),
                Collections.singletonList(browserGroup()));

        assertEquals(BROWSER_GROUP_SEED_HASH, actualHash, "browser group seed content hash");
    }

    /**
     * 0027 的默认图把 {@code authentication} 放在首位：宿主在交互之外完成认证后，执行链的
     * 认证任务继承该认证的可信因子证据，ACR 才能按累积证据推导（含 TOTP 时达到 mfa）。
     */
    @Test
    void browserAuthSeedMatchesContentHash() {
        String actualHash = new FlowContentHashCalculator().calculate("browser", "浏览器登录",
                "授权服务器默认浏览器登录流程", browserAuthExecutions(), browserAuthEdges(),
                Collections.singletonList(browserGroup()));

        assertEquals(BROWSER_AUTH_SEED_HASH, actualHash, "browser auth seed content hash");
    }

    @Test
    void browserAuthSeedDeclaresAuthenticationBeforeIdentityVerification() {
        List<Map<String, Object>> executions = browserAuthExecutions();
        assertEquals("authentication", executions.get(0).get("taskId"));
        assertEquals("identity-verification", executions.get(1).get("taskId"));
    }

    @Test
    void defaultBrowserGroupSeedPassesFrameworkGroupValidation() {
        List<com.github.sparkzxl.iam.flow.graph.ManagedFlowTopologyDiagnostic> diagnostics =
                new FlowTopologyValidator(new FlowTaskRegistry(
                        Collections.<FlowTask>singletonList(verificationTask()),
                        Collections.singletonList(verificationConditionEvaluator())))
                        .validateGroupDefinitions(browserDefinition());

        assertTrue(diagnostics.isEmpty(), diagnostics.toString());
    }

    @Test
    void bothDialectMigrationsCarryTheSameSeedHashAndGroup() throws IOException {
        for (String dialect : Arrays.asList("mysql", "kingbase")) {
            Path migration = projectRoot().resolve("scripts/sql/spark-iam-migration/" + dialect
                    + "/0025-flow-default-group-seed-" + dialect + ".sql");
            String sql = new String(Files.readAllBytes(migration), StandardCharsets.UTF_8);
            assertTrue(sql.contains(BROWSER_GROUP_SEED_HASH_LEGACY),
                    dialect + " migration must carry the browser group seed hash");
            assertTrue(sql.contains(GROUP_KEY),
                    dialect + " migration must seed the " + GROUP_KEY + " group");
            assertTrue(sql.contains("'verification-required-condition'"),
                    dialect + " migration must relocate the condition onto the group");
        }
    }

    @Test
    void bothDialectAuthSeedMigrationsCarryTheSameHashAndAuthenticationNode() throws IOException {
        for (String dialect : Arrays.asList("mysql", "kingbase")) {
            Path migration = projectRoot().resolve("scripts/sql/spark-iam-migration/" + dialect
                    + "/0027-flow-browser-authentication-seed-" + dialect + ".sql");
            String sql = new String(Files.readAllBytes(migration), StandardCharsets.UTF_8);
            assertTrue(sql.contains(BROWSER_AUTH_SEED_HASH_LEGACY),
                    dialect + " migration must carry the browser auth seed hash");
            assertTrue(sql.contains("'authentication'"),
                    dialect + " migration must seed the authentication node");
        }
    }

    /**
     * 历史迁移文件固化的摘要是 {@code action} 退役前的算法结果，与当前算法必然不同。
     *
     * <p>该断言用于防止后来者为了让"迁移文件包含当前摘要"而回改历史 0025/0027 脚本；占位摘要
     * 由一次性重算入口收敛，不由历史脚本承担。</p>
     */
    @Test
    void legacyMigrationHashesDifferFromRetiredActionAlgorithmHashes() {
        assertNotEquals(BROWSER_GROUP_SEED_HASH_LEGACY, BROWSER_GROUP_SEED_HASH,
                "0025 历史摘要在 action 退役后必须与当前算法不同");
        assertNotEquals(BROWSER_AUTH_SEED_HASH_LEGACY, BROWSER_AUTH_SEED_HASH,
                "0027 历史摘要在 action 退役后必须与当前算法不同");
    }

    private static FlowDefinition browserDefinition() {
        List<FlowExecution> executions = new ArrayList<FlowExecution>();
        for (Map<String, Object> execution : browserExecutions()) {
            executions.add(new FlowExecution(String.valueOf(execution.get("taskId")),
                    String.valueOf(execution.get("taskId")),
                    ExecutionRequirement.valueOf(String.valueOf(execution.get("requirement"))),
                    0, (String) execution.get("conditionEvaluatorId"), null));
        }
        return new FlowDefinition("browser-default", FlowType.BROWSER, "浏览器登录",
                "授权服务器默认浏览器登录流程", true, executions, Arrays.asList(
                new FlowEdge("identity-verification-success", "identity-verification",
                        FlowOutcome.SUCCESS, "verification", false),
                new FlowEdge("verification-success", "verification",
                        FlowOutcome.SUCCESS, "consent", false),
                new FlowEdge("consent-success", "consent",
                        FlowOutcome.SUCCESS, null, false)),
                Collections.singletonList(new FlowGroup(GROUP_KEY, FlowGroupType.SUBFLOW,
                        ExecutionRequirement.CONDITIONAL,
                        Collections.singletonList("verification"), CONDITION_ID, null)));
    }

    private static List<Map<String, Object>> browserExecutions() {
        return Arrays.asList(
                execution("identity-verification", "REQUIRED", null),
                execution("verification", "REQUIRED", null),
                execution("consent", "CONDITIONAL", "consent-condition"));
    }

    private static List<Map<String, Object>> browserAuthExecutions() {
        return Arrays.asList(
                execution("authentication", "REQUIRED", null),
                execution("identity-verification", "REQUIRED", null),
                execution("verification", "REQUIRED", null),
                execution("consent", "CONDITIONAL", "consent-condition"));
    }

    private static List<Map<String, Object>> browserAuthEdges() {
        return sequentialEdges(browserAuthExecutions());
    }

    private static List<Map<String, Object>> browserEdges() {
        return sequentialEdges(browserExecutions());
    }

    private static List<Map<String, Object>> sequentialEdges(List<Map<String, Object>> executions) {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (int index = 0; index < executions.size(); index++) {
            String sourceKey = (String) executions.get(index).get("taskId");
            String targetKey = index == executions.size() - 1
                    ? null : (String) executions.get(index + 1).get("taskId");
            result.add(edge(sourceKey, targetKey, "NEXT", "SUCCESS",
                    targetKey == null ? "默认成功结束" : "默认成功路径", 10));
            result.add(edge(sourceKey, null, "TERMINATE", "ERROR", "任务错误结束", 20));
            result.add(edge(sourceKey, targetKey, "NEXT", "SKIPPED",
                    targetKey == null ? "任务跳过结束" : "任务跳过继续", 30));
        }
        return result;
    }

    private static Map<String, Object> browserGroup() {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("groupKey", GROUP_KEY);
        value.put("type", "SUBFLOW");
        value.put("requirement", "CONDITIONAL");
        value.put("conditionEvaluatorId", CONDITION_ID);
        value.put("parentGroupKey", null);
        value.put("memberFlowNodeKeys", Collections.singletonList("verification"));
        return value;
    }

    private static Map<String, Object> execution(String taskId, String requirement,
                                                 String conditionEvaluatorId) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("taskId", taskId);
        value.put("requirement", requirement);
        value.put("conditionEvaluatorId", conditionEvaluatorId);
        value.put("config", null);
        return value;
    }

    private static Map<String, Object> edge(String source, String target, String directive,
                                            String outcome, String label, int sortNo) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("routeDirective", directive);
        value.put("outcome", outcome);
        value.put("label", label);
        value.put("sortNo", sortNo);
        return value;
    }

    private static FlowTask verificationTask() {
        return new FlowTask() {
            @Override
            public String id() {
                return "verification";
            }

            @Override
            public String displayName() {
                return "附加验证";
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContracts.contract(com.github.sparkzxl.iam.flow.FlowTaskEnum.VERIFICATION);
            }

            @Override
            public FlowTaskDescriptor descriptor() {
                return new FlowTaskDescriptor("verification", null,
                        Collections.singleton(FlowType.BROWSER),
                        new LinkedHashSet<FlowOutcome>(Arrays.asList(FlowOutcome.SUCCESS,
                                FlowOutcome.ERROR, FlowOutcome.SKIPPED)),
                        new LinkedHashSet<String>(Collections.singletonList(CONDITION_ID)),
                        new LinkedHashSet<FlowGatewayType>(
                                Collections.singletonList(FlowGatewayType.ACTIVATION)));
            }

            @Override
            public FlowTaskResult execute(FlowContext context) {
                return FlowTaskResult.Skip.INSTANCE;
            }
        };
    }

    private static ConditionEvaluator verificationConditionEvaluator() {
        return new ConditionEvaluator() {
            @Override
            public String id() {
                return CONDITION_ID;
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContracts.contract(ConditionEvaluatorEnum.VERIFICATION_CONDITION);
            }

            @Override
            public boolean evaluate(FlowContext context) {
                return true;
            }
        };
    }

    private static Path projectRoot() {
        try {
            Path testClasses = Paths.get(FlowDefaultGroupSeedTest.class
                            .getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath().normalize();
            return testClasses.getParent().getParent().getParent();
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve project root", exception);
        }
    }
}
