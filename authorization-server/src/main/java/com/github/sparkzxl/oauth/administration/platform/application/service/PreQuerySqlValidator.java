package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * 工单前置查询 SQL 校验器（A-05，2026-11-05）。
 *
 * <p>前置查询只能在工单执行期（step-up 之后）对目标库运行，且必须是<b>单条只读
 * SELECT</b>。JSqlParser 在离线依赖仓库中不可得，本实现采用保守的词法规则：</p>
 * <ul>
 * <li>去注释后非空；全文禁止 {@code --}、{@code #}、{@code /*} 注释标记；</li>
 * <li>仅一条语句：去除字符串字面量后只允许末尾一个 {@code ;}（或无）；</li>
 * <li>首个关键字必须是 {@code SELECT} 或 {@code WITH}；</li>
 * <li>危险词黑名单：{@code INTO OUTFILE / INTO DUMPFILE / LOAD_FILE / SLEEP /
 * BENCHMARK / pg_read_file / pg_ls_dir / COPY / xp_cmdshell / OPENROWSET /
 * OPENQUERY / DBMS_JAVA / UTL_FILE / SYS.ANY} 等；</li>
 * <li>语句内不得再出现 {@code INTO}（SELECT ... INTO 变量表/文件）与
 * {@code FOR UPDATE}（写锁意图）。</li>
 * </ul>
 *
 * <p>该校验是纵深防御的一层，执行侧另有 {@code queryTimeout}、{@code maxRows}、
 * 只读事务兜底。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public final class PreQuerySqlValidator {

    private static final Set<String> FORBIDDEN_KEYWORDS = new HashSet<>(Arrays.asList(
            "sleep", "benchmark", "load_file", "outfile", "dumpfile",
            "pg_read_file", "pg_ls_dir", "pg_sleep", "copy", "xp_cmdshell",
            "openrowset", "openquery", "dbms_java", "utl_file", "utl_http",
            "dbms_lob", "sys.any", "lo_import", "lo_export", "load data"));

    private PreQuerySqlValidator() {
    }

    /**
     * 校验前置查询 SQL；违规抛 {@link IllegalArgumentException}。
     *
     * @param preQuerySql 模板变量已解析的前置查询 SQL
     */
    public static void validate(String preQuerySql) {
        if (StringUtils.isBlank(preQuerySql)) {
            throw new IllegalArgumentException("前置查询 SQL 不能为空");
        }
        String withoutLiterals = stripStringLiterals(preQuerySql.trim());
        String normalized = withoutLiterals.toLowerCase(Locale.ROOT);
        if (normalized.indexOf("--") >= 0 || normalized.indexOf("/*") >= 0
                || normalized.indexOf("*/") >= 0 || normalized.indexOf('#') >= 0) {
            throw new IllegalArgumentException("前置查询 SQL 不允许包含注释");
        }
        String withoutTrailingSemicolon = normalized.endsWith(";")
                ? normalized.substring(0, normalized.length() - 1) : normalized;
        if (withoutTrailingSemicolon.indexOf(';') >= 0) {
            throw new IllegalArgumentException("前置查询 SQL 只允许单条语句");
        }
        String leading = withoutTrailingSemicolon.trim();
        if (!(leading.startsWith("select ") || leading.startsWith("select\t")
                || leading.startsWith("with ") || "select".equals(leading))) {
            throw new IllegalArgumentException("前置查询 SQL 只允许 SELECT/WITH 查询");
        }
        for (String keyword : FORBIDDEN_KEYWORDS) {
            if (containsWord(withoutTrailingSemicolon, keyword)) {
                throw new IllegalArgumentException("前置查询 SQL 包含禁止的关键字: " + keyword);
            }
        }
        if (containsWord(withoutTrailingSemicolon, "into") || containsWord(withoutTrailingSemicolon, "for update")) {
            throw new IllegalArgumentException("前置查询 SQL 不允许 INTO / FOR UPDATE 子句");
        }
    }

    private static boolean containsWord(String normalizedSql, String keyword) {
        if (keyword.indexOf(' ') >= 0) {
            return normalizedSql.contains(keyword);
        }
        int index = normalizedSql.indexOf(keyword);
        while (index >= 0) {
            boolean leftOk = index == 0 || !isWordChar(normalizedSql.charAt(index - 1));
            int end = index + keyword.length();
            boolean rightOk = end >= normalizedSql.length() || !isWordChar(normalizedSql.charAt(end));
            if (leftOk && rightOk) {
                return true;
            }
            index = normalizedSql.indexOf(keyword, index + 1);
        }
        return false;
    }

    private static boolean isWordChar(char candidate) {
        return Character.isLetterOrDigit(candidate) || candidate == '_' || candidate == '.';
    }

    private static String stripStringLiterals(String sql) {
        StringBuilder result = new StringBuilder(sql.length());
        boolean inSingle = false;
        boolean inDouble = false;
        boolean inBacktick = false;
        for (int i = 0; i < sql.length(); i++) {
            char current = sql.charAt(i);
            if (inSingle) {
                if (current == '\'') {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == '\'') {
                        i++;
                    } else {
                        inSingle = false;
                        result.append('\'');
                    }
                }
                continue;
            }
            if (inDouble) {
                if (current == '"') {
                    inDouble = false;
                    result.append('"');
                }
                continue;
            }
            if (inBacktick) {
                if (current == '`') {
                    inBacktick = false;
                    result.append('`');
                }
                continue;
            }
            if (current == '\'') {
                inSingle = true;
                result.append('\'');
                continue;
            }
            if (current == '"') {
                inDouble = true;
                result.append('"');
                continue;
            }
            if (current == '`') {
                inBacktick = true;
                result.append('`');
                continue;
            }
            result.append(current);
        }
        return result.toString();
    }
}
