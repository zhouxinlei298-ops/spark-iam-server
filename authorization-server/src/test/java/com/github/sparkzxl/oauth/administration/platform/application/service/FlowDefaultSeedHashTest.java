package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 平台默认 Flow 种子摘要必须与运行时规范化摘要保持一致。
 *
 * <p>结果边镜像列 {@code action} 退役后，摘要输入串不再包含 {@code action}，因此下方常量是
 * 新算法下对历史种子形状（0005 基线）的结果。库中存量行的 {@code content_hash} 由
 * {@code FlowContentHashRecalculationService} 的一次性入口收敛到同一算法，本测试锁定算法本身，
 * 防止 Java 侧摘要再次漂移。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-22
 */
class FlowDefaultSeedHashTest {

    @Test
    void calculatesSeedHashesForAllDefaultFlows() {
        assertSeedHash("browser", "浏览器登录", "授权服务器默认浏览器登录流程",
                "05f0f3f87b900b8ac88b1204c3a4e44bac8d65d9f2f77951808bfd5513774762",
                execution("identity-verification", "REQUIRED", null),
                execution("verification", "CONDITIONAL", "verification-required-condition"),
                execution("consent", "CONDITIONAL", "consent-condition"));

        assertSeedHash("direct-grant", "直接授权", "令牌端点直接授权流程",
                "28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38",
                execution("verification", "REQUIRED", null));

        assertSeedHash("social-login", "社交登录", "社交账号登录身份物化流程",
                "7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125",
                execution("social-profile-load-normalize", "REQUIRED", null),
                execution("social-account-persistence", "REQUIRED", null),
                execution("social-login-ticket-issue", "REQUIRED", null));

        assertSeedHash("oauth2-client-login", "OAuth2 客户端登录", "OAuth2 客户端登录身份物化流程",
                "e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4",
                execution("oauth2-userinfo", "REQUIRED", null),
                execution("remote-profile-normalize", "REQUIRED", null),
                execution("local-principal-map", "REQUIRED", null),
                execution("local-identity-required", "REQUIRED", null),
                execution("client-login-policy", "REQUIRED", null),
                execution("authorized-client-persist", "REQUIRED", null));

        assertSeedHash("oidc-client-login", "OIDC 客户端登录", "OIDC 客户端登录身份物化流程",
                "33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538",
                execution("oidc-userinfo", "REQUIRED", null),
                execution("oidc-verified-claims", "REQUIRED", null),
                execution("oidc-principal-map", "REQUIRED", null),
                execution("local-identity-required", "REQUIRED", null),
                execution("oidc-login-policy", "REQUIRED", null),
                execution("oidc-authorized-client-save", "REQUIRED", null),
                execution("oidc-session-or-ticket-issue", "REQUIRED", null));
    }

    private static void assertSeedHash(String flowType, String displayName, String description,
                                       String expectedHash, Map<String, Object>... executions) {
        String actualHash = new FlowContentHashCalculator().calculate(flowType, displayName,
                description, Arrays.asList(executions), defaultEdges(executions));

        assertEquals(expectedHash, actualHash, flowType + " seed content hash");
    }

    private static List<Map<String, Object>> defaultEdges(Map<String, Object>... executions) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (int index = 0; index < executions.length; index++) {
            Map<String, Object> source = executions[index];
            String sourceKey = (String) source.get("taskId");
            String targetKey = index == executions.length - 1
                    ? null : (String) executions[index + 1].get("taskId");
            result.add(edge(sourceKey, targetKey, "NEXT", "SUCCESS",
                    targetKey == null ? "默认成功结束" : "默认成功路径", 10));
            result.add(edge(sourceKey, null, "TERMINATE", "ERROR", "任务错误结束", 20));
            result.add(edge(sourceKey, targetKey, "NEXT", "SKIPPED",
                    targetKey == null ? "任务跳过结束" : "任务跳过继续", 30));
        }
        return result;
    }

    private static Map<String, Object> execution(String taskId, String requirement,
                                                 String conditionEvaluatorId) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("taskId", taskId);
        value.put("requirement", requirement);
        value.put("conditionEvaluatorId", conditionEvaluatorId);
        value.put("config", null);
        return value;
    }

    private static Map<String, Object> edge(String source, String target, String directive,
                                            String outcome, String label, int sortNo) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("routeDirective", directive);
        value.put("outcome", outcome);
        value.put("label", label);
        value.put("sortNo", sortNo);
        return value;
    }
}
