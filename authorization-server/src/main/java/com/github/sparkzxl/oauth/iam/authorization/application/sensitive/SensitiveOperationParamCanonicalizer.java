package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

/**
 * operationHash 参数值归一化器（051 方案 §4.2 / B3）。
 *
 * <p>挑战创建与执行守卫两侧共用：参与 hash 的参数值先经本类归一再拼接，
 * 保证"语义相同、字节不同"的参数不会造成"验证通过却执行被拒"。规则只有三条：
 * 字符串 trim；日期统一 {@code yyyy-MM-dd HH:mm:ss}；数字规范化（去前导零、去尾零、
 * 整数无小数点）。无法识别格式的值原样 trim 返回，不做启发式转换。</p>
 *
 * <p>本类是 hash 稳定性的根基，任何归一规则变更都会使存量挑战与证据失配，
 * 修改必须同步两侧并保留黄金向量测试。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public final class SensitiveOperationParamCanonicalizer {

    private static final DateTimeFormatter DATE_TIME_OUTPUT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern ISO_LOCAL_DATE_TIME = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}(:\\d{2})?(\\.\\d{1,9})?(Z|[+-]\\d{2}:?\\d{2})?$");
    private static final Pattern ISO_LOCAL_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern DECIMAL = Pattern.compile("^[+-]?\\d+(\\.\\d+)?$");

    private SensitiveOperationParamCanonicalizer() {
    }

    /**
     * 归一单个参数值。
     *
     * @param raw 原始值；{@code null} 按空串处理
     * @return 归一后的值
     */
    public static String canonicalize(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return value;
        }
        String dateTime = canonicalizeDateTime(value);
        if (dateTime != null) {
            return dateTime;
        }
        String number = canonicalizeNumber(value);
        if (number != null) {
            return number;
        }
        return value;
    }

    private static String canonicalizeDateTime(String value) {
        if (ISO_LOCAL_DATE.matcher(value).matches()) {
            return LocalDate.parse(value).atStartOfDay().format(DATE_TIME_OUTPUT);
        }
        if (ISO_LOCAL_DATE_TIME.matcher(value).matches()) {
            String normalized = value.replace('T', ' ');
            int zoneIndex = normalized.indexOf('Z');
            if (zoneIndex < 0) {
                zoneIndex = normalized.indexOf('+');
                if (zoneIndex < 0 && normalized.matches(".*-\\d{2}:?\\d{2}$")
                        && normalized.lastIndexOf('-') > 10) {
                    zoneIndex = normalized.lastIndexOf('-');
                }
            }
            if (zoneIndex > 0) {
                normalized = normalized.substring(0, zoneIndex).trim();
            }
            LocalDateTime parsed = parseLocalDateTime(normalized);
            return parsed == null ? null : parsed.format(DATE_TIME_OUTPUT);
        }
        return null;
    }

    private static LocalDateTime parseLocalDateTime(String value) {
        try {
            int fraction = value.indexOf('.');
            String base = fraction > 0 ? value.substring(0, fraction) : value;
            String[] parts = base.split(" ");
            if (parts.length != 2) {
                return null;
            }
            LocalDate date = LocalDate.parse(parts[0]);
            String[] time = parts[1].split(":");
            int hour = Integer.parseInt(time[0]);
            int minute = Integer.parseInt(time[1]);
            int second = time.length > 2 ? Integer.parseInt(time[2]) : 0;
            return LocalDateTime.of(date.getYear(), date.getMonthValue(), date.getDayOfMonth(),
                    hour, minute, second);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String canonicalizeNumber(String value) {
        if (!DECIMAL.matcher(value).matches()) {
            return null;
        }
        try {
            java.math.BigDecimal decimal = new java.math.BigDecimal(value);
            if (decimal.scale() <= 0) {
                return Long.toString(decimal.longValueExact());
            }
            return decimal.stripTrailingZeros().toPlainString();
        } catch (ArithmeticException | NumberFormatException exception) {
            return null;
        }
    }
}
