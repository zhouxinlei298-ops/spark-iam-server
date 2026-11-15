package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadFormatPolicy;

/**
 * 数据库存储的格式规则适配，NULL禁止新上传。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssUploadFormatCodec {

    private OssUploadFormatCodec() {
    }

    /**
     * 解析持久化格式列表，拒绝非法编码；支持内置格式和管理员配置的自定义扩展名。
     *
     * @param json 持久化文件格式的JSON数组文本
     * @return 规范化的文件格式列表
     */
    public static List<String> parse(String json) {
        if (json == null) {
            return Collections.emptyList();
        }
        try {
            JsonNode values = new ObjectMapper().readTree(json);
            if (!values.isArray() || values.size() > 32) {
                throw new IllegalArgumentException();
            }
            List<String> formats = new ArrayList<>();
            for (JsonNode value : values) {
                if (!value.isTextual()) {
                    throw new IllegalArgumentException();
                }
                formats.add(value.asText());
            }
            return OssUploadFormatPolicy.normalize(formats);
        } catch (Exception e) {
            throw new IllegalArgumentException("附件格式规则必须为规范化数组");
        }
    }

    /**
     * 将规范化格式列表编码为JSON数组。
     *
     * @param formats 冻结的文件扩展名白名单
     * @return 文件格式列表的JSON数组文本
     */
    public static String encode(Collection<String> formats) {
        try {
            return new ObjectMapper().writeValueAsString(OssUploadFormatPolicy.normalize(formats));
        } catch (Exception e) {
            throw new IllegalArgumentException("附件格式规则非法");
        }
    }
}
