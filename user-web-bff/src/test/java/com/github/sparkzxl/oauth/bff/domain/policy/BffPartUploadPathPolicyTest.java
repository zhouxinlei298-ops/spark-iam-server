package com.github.sparkzxl.oauth.bff.domain.policy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 接片路径白名单测试：精确匹配与上下文路径前缀。
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
class BffPartUploadPathPolicyTest {

    /**
     * 精确路径 + PUT 命中：请求URI含上下文前缀时与声明前缀拼接比对。
     */
    @Test
    void matchesExactPartPath() {
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "PUT", "/bff/admin/file_chunk/multipart/part", "")).isTrue();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "PUT", "/api/bff/admin/file_chunk/multipart/part", "/api")).isTrue();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "put", "/bff/admin/file_chunk/multipart/part", "")).isTrue();
    }

    /**
     * 同路径非 PUT 方法不命中：CSRF 豁免只覆盖以签名为凭据的分片上传。
     */
    @Test
    void rejectsNonPutMethods() {
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "POST", "/bff/admin/file_chunk/multipart/part", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "GET", "/bff/admin/file_chunk/multipart/part", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                null, "/bff/admin/file_chunk/multipart/part", "")).isFalse();
    }

    /**
     * 相邻路径不命中。
     */
    @Test
    void rejectsAdjacentPaths() {
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "PUT", "/bff/admin/file_chunk/multipart/init", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "PUT", "/bff/admin/file_chunk/multipart/part/extra", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload("PUT", null, "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "PUT", "/bff/admin/file_chunk", "")).isFalse();
    }
}
