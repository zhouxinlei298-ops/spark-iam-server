package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * SensitiveOperationParamCanonicalizer 黄金向量测试（051 方案 B3：归一规则锁定）。
 *
 * <p>本测试锁死归一规则：任何规则变更都会使存量挑战与证据失配，必须显式评估。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationParamCanonicalizerTest {

    @Test
    void trimsPlainStringsAndKeepsUnknownFormatsUntouched() {
        assertEquals("abc", SensitiveOperationParamCanonicalizer.canonicalize("  abc  "));
        assertEquals("", SensitiveOperationParamCanonicalizer.canonicalize(null));
        assertEquals("", SensitiveOperationParamCanonicalizer.canonicalize("   "));
        // 非日期非数字的值只做 trim。
        assertEquals("DROP TABLE users;", SensitiveOperationParamCanonicalizer.canonicalize(" DROP TABLE users; "));
    }

    @Test
    void normalizesDateTimeToUniformPattern() {
        assertEquals("2026-10-31 08:00:00",
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31T08:00:00"));
        assertEquals("2026-10-31 08:00:00",
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31 08:00"));
        assertEquals("2026-10-31 08:00:00",
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31T08:00:00.123"));
        assertEquals("2026-10-31 08:00:00",
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31T08:00:00+08:00"));
        assertEquals("2026-10-31 00:00:00",
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31"));
        // 语义相同、字节不同的两侧归一后一致（B3 核心断言）。
        assertEquals(SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31T08:00:00"),
                SensitiveOperationParamCanonicalizer.canonicalize("2026-10-31 08:00:00 "));
    }

    @Test
    void normalizesNumbers() {
        assertEquals("123", SensitiveOperationParamCanonicalizer.canonicalize("0123"));
        assertEquals("123", SensitiveOperationParamCanonicalizer.canonicalize("123.0"));
        assertEquals("1.5", SensitiveOperationParamCanonicalizer.canonicalize("1.50"));
        assertEquals("-42", SensitiveOperationParamCanonicalizer.canonicalize("-42"));
    }

    @Test
    void keepsLongDigitStringsThatAreNotIdsUntouched() {
        // 工单号/手机号等长数字串不得被数值化改写（防精度丢失与格式漂移）。
        String orderNo = "1874579026459521024";
        assertEquals(orderNo, SensitiveOperationParamCanonicalizer.canonicalize(orderNo));
        assertNotEquals("1e15", SensitiveOperationParamCanonicalizer.canonicalize(orderNo));
    }

    @Test
    void hashIsStableAcrossParamOrderAndCanonicalEquivalence() {
        java.util.Set<String> hashParams = SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams();
        Map<String, String> left = new LinkedHashMap<>();
        left.put("id", "123");
        Map<String, String> right = new HashMap<>();
        right.put("id", "0123.0");

        String leftHash = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE",
                "WO-1", hashParams, left);
        String rightHash = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE",
                "WO-1", hashParams, right);
        // 注册表当前只声明 id；id 归一后一致 → 哈希一致。
        assertEquals(leftHash, rightHash);
        assertEquals(64, leftHash.length());
        assertTrue(leftHash.matches("[0-9a-f]{64}"));
    }

    @Test
    void hashChangesWhenReferenceOrTypeChanges() {
        Map<String, String> params = new HashMap<>();
        params.put("id", "123");
        String base = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE", "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params);
        assertNotEquals(base, SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE",
                "WO-2", SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params));
        assertNotEquals(base, SensitiveOperationHashCalculator.compute("USER_DELETE", "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params));
    }

    @Test
    void missingDeclaredParamParticipatesAsEmpty() {
        Map<String, String> params = new HashMap<>();
        params.put("id", "123");
        String withBlank = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE", "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params);
        params.put("id", "");
        String blank = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE", "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params);
        params.remove("id");
        String missing = SensitiveOperationHashCalculator.compute("SQL_WORK_ORDER_EXECUTE", "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params);
        assertEquals(blank, missing);
        assertNotEquals(withBlank, blank);
    }

    @Test
    void parseResolvesRegisteredNamesOnly() {
        assertEquals(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE,
                SensitiveOperationType.parse("SQL_WORK_ORDER_EXECUTE"));
        assertEquals(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE,
                SensitiveOperationType.parse(" SQL_WORK_ORDER_EXECUTE "));
        assertNull(SensitiveOperationType.parse("WORK_ORDER_EXECUTE"));
        assertNull(SensitiveOperationType.parse(null));
        assertNull(SensitiveOperationType.parse(""));
    }

    @Test
    void summaryRendersReferenceWithoutBraceInjection() {
        assertEquals("执行 SQL 工单「WO-1」",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.renderSummary("WO-1"));
        String rendered = SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.renderSummary("{evil}");
        assertEquals("执行 SQL 工单「(evil)」", rendered);
    }
}
