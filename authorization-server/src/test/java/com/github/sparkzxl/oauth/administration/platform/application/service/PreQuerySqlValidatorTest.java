package com.github.sparkzxl.oauth.administration.platform.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 前置查询 SQL 校验器单元测试（A-05）。
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class PreQuerySqlValidatorTest {

    @Test
    void acceptsPlainSingleSelect() {
        assertDoesNotThrow(() -> PreQuerySqlValidator.validate(
                "SELECT project_code FROM t_project WHERE status = '1'"));
        assertDoesNotThrow(() -> PreQuerySqlValidator.validate(
                "SELECT code FROM t_project;"));
        assertDoesNotThrow(() -> PreQuerySqlValidator.validate(
                "WITH active AS (SELECT id FROM t_project) SELECT id FROM active"));
    }

    @Test
    void rejectsTimeDelayAndDangerousFunctions() {
        assertRejects("SELECT SLEEP(3)", "sleep");
        assertRejects("SELECT BENCHMARK(1000000, MD5('x'))", "benchmark");
        assertRejects("SELECT LOAD_FILE('/etc/passwd')", "load_file");
        assertRejects("SELECT * FROM t INTO OUTFILE '/tmp/x'", "outfile");
        assertRejects("COPY t TO '/tmp/x'", "只允许 SELECT/WITH");
    }

    @Test
    void rejectsMultipleStatements() {
        assertRejects("SELECT 1; DROP TABLE t", "单条语句");
        assertRejects("SELECT 1;SELECT 2", "单条语句");
    }

    @Test
    void rejectsCommentsAndWriteIntent() {
        assertRejects("SELECT 1 -- comment", "注释");
        assertRejects("SELECT /* hint */ 1", "注释");
        assertRejects("SELECT # comment", "注释");
        assertRejects("SELECT id INTO t_backup FROM t", "INTO");
        assertRejects("SELECT id FROM t FOR UPDATE", "INTO / FOR UPDATE");
    }

    @Test
    void forbiddenKeywordInsideStringLiteralIsAccepted() {
        // 字面量内容不是执行语义：剥离后无危险词即放行
        assertDoesNotThrow(() -> PreQuerySqlValidator.validate(
                "SELECT code FROM t_project WHERE remark = 'sleep well'"));
        assertDoesNotThrow(() -> PreQuerySqlValidator.validate(
                "SELECT code FROM t_project WHERE path = 'a--b'"));
    }

    @Test
    void rejectsNonSelectLeadingKeyword() {
        assertRejects("UPDATE t SET a = 1", "只允许 SELECT/WITH");
        assertRejects("DELETE FROM t", "只允许 SELECT/WITH");
        assertRejects("", "不能为空");
    }

    private void assertRejects(String sql, String expectedPart) {
        Exception exception = assertThrows(IllegalArgumentException.class,
                () -> PreQuerySqlValidator.validate(sql));
        assertTrue(exception.getMessage().contains(expectedPart),
                "异常应包含「" + expectedPart + "」: " + exception.getMessage());
    }
}
