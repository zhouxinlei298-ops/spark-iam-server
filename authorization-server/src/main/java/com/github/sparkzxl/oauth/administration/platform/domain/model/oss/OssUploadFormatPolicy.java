package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 平台附件格式基础规则；不包含文件大小策略。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssUploadFormatPolicy {

    private static final int MAX_FORMAT_COUNT = 32;

    private static final Pattern CANONICAL_FORMAT = Pattern.compile("[a-z0-9]{1,16}");

    private static final Set<String> PARSABLE =
            Collections.unmodifiableSet(
                    new TreeSet<>(
                            Arrays.asList(
                                    "xls", "xlsx", "doc", "docx", "pdf", "jpg", "jpeg", "png",
                                    "gif")));

    private static final Set<String> BLOCKED_EXECUTABLE =
            Collections.unmodifiableSet(
                    new TreeSet<>(
                            Arrays.asList(
                                    "sh", "bash", "zsh", "ksh", "csh", "bat", "cmd", "com",
                                    "exe", "dll", "scr", "ps1", "psm1", "vbs", "vbe", "js",
                                    "jse", "mjs", "cjs", "wsf", "wsh", "wsc", "hta", "jar",
                                    "jnlp", "msi", "msp", "mst", "apk", "php", "phtml", "jsp",
                                    "jspx", "asp", "aspx", "cgi", "pl", "py", "rb", "html",
                                    "htm", "svg", "xml")));

    private OssUploadFormatPolicy() {
    }

    /**
     * 判断扩展名是否具有默认的真实内容解析器。
     *
     * @param extension 扩展名参数
     * @return 是否成功
     */
    public static boolean parsable(String extension) {
        return extension != null && PARSABLE.contains(extension);
    }

    /**
     * 判断扩展名是否允许进入上传会话；历史配置也必须再次通过脚本和可执行格式拦截。
     *
     * @param extension 已从文件名提取的规范化扩展名
     * @param formats 冻结的文件格式白名单
     * @return 是否成功
     */
    public static boolean uploadAllowed(String extension, Collection<String> formats) {
        return extension != null
                && !BLOCKED_EXECUTABLE.contains(extension)
                && CANONICAL_FORMAT.matcher(extension).matches()
                && formats != null
                && formats.contains(extension);
    }

    /**
     * 规范化文件格式白名单，留空表示禁止新上传。除默认解析格式外，允许管理员配置
     * 安全的规范化自定义扩展名；自定义格式按通用字节流校验。
     *
     * @param values 待规范化的扩展名列表，空列表禁止新上传
     * @return 规范化且去重后的文件格式白名单
     */
    public static List<String> normalize(Collection<String> values) {
        if (values == null) {
            return Collections.emptyList();
        }
        Set<String> result = new TreeSet<>();
        for (String value : values) {
            String canonical = canonical(value);
            if (canonical != null && BLOCKED_EXECUTABLE.contains(canonical)) {
                throw new IllegalArgumentException("脚本和可执行附件格式不允许配置");
            }
            if (canonical == null) {
                throw new IllegalArgumentException("附件格式必须为1-16位小写字母或数字");
            }
            if (result.add(canonical) && result.size() > MAX_FORMAT_COUNT) {
                throw new IllegalArgumentException("附件格式数量不能超过32个");
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(result));
    }

    private static String canonical(String value) {
        if (value == null) {
            return null;
        }
        String canonical = value.trim().toLowerCase(Locale.ROOT);
        if (canonical.startsWith(".")) {
            canonical = canonical.substring(1);
        }
        return CANONICAL_FORMAT.matcher(canonical).matches() ? canonical : null;
    }
}
