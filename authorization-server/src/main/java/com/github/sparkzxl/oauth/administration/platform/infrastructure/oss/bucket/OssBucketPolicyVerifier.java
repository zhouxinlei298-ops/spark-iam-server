package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Iterator;

/**
 * 桶策略保守检查；无法识别或任何匿名Allow都拒绝私有桶验收。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssBucketPolicyVerifier {

    private OssBucketPolicyVerifier() {
    }

    /**
     * 无策略表示未向匿名主体授权；非空策略必须具有明确Statement结构。
     *
     * @param policy 供应商返回的桶策略JSON，空策略表示未公开授权
     * @return 不存在匿名允许规则时返回true
     */
    public static boolean hasNoAnonymousAllow(String policy) {
        if (policy == null || policy.trim().isEmpty()) {
            return true;
        }
        try {
            JsonNode root =
                    new ObjectMapper()
                            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                            .readTree(policy);
            JsonNode statements = root.get("Statement");
            if (statements == null || !(statements.isArray() || statements.isObject())) {
                return false;
            }
            if (statements.isObject()) {
                return safe(statements);
            }
            for (JsonNode statement : statements) {
                if (!safe(statement)) {
                    return false;
                }
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean safe(JsonNode statement) {
        if (!statement.isObject()) {
            return false;
        }
        String effect = statement.path("Effect").asText();
        if ("Deny".equals(effect)) {
            return true;
        }
        if (!"Allow".equals(effect) || statement.has("NotPrincipal")) {
            return false;
        }
        JsonNode principal = statement.get("Principal");
        if (principal == null) {
            return false;
        }
        return explicit(principal);
    }

    private static boolean explicit(JsonNode node) {
        if (node.isTextual()) {
            return !node.textValue().trim().isEmpty() && !node.textValue().contains("*");
        }
        if (node.isArray()) {
            if (node.size() == 0) {
                return false;
            }
            for (JsonNode child : node) {
                if (!explicit(child)) {
                    return false;
                }
            }
            return true;
        }
        if (node.isObject()) {
            if (node.size() == 0) {
                return false;
            }
            Iterator<JsonNode> values = node.elements();
            while (values.hasNext()) {
                if (!explicit(values.next())) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }
}
