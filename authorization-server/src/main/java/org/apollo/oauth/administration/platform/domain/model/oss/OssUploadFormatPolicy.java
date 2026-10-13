package org.apollo.oauth.administration.platform.domain.model.oss;

import java.util.*;

/**
 * 平台附件格式基础规则；不包含文件大小策略。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssUploadFormatPolicy {

    private static final Set<String> SUPPORTED =
            Collections.unmodifiableSet(
                    new TreeSet<>(
                            Arrays.asList(
                                    "xls", "xlsx", "doc", "docx", "pdf", "jpg", "jpeg", "png",
                                    "gif")));

    /**
     * 判断扩展名是否具有受支持的真实内容解析器。
     *
     * @param extension extension参数
     * @return 是否成功
     */
    public static boolean supported(String extension) {
        return SUPPORTED.contains(extension);
    }

    private OssUploadFormatPolicy() {
    }

    /**
     * 规范化文件格式白名单，留空表示禁止新上传。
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
            if (value == null || !SUPPORTED.contains(value) || !result.add(value)) {
                throw new IllegalArgumentException("附件格式必须为受支持的规范化编码");
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(result));
    }
}
