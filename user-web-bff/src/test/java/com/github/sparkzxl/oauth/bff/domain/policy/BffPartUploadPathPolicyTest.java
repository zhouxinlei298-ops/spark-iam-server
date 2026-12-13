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
     * 精确路径命中：请求URI含上下文前缀时与声明前缀拼接比对。
     */
    @Test
    void matchesExactPartPath() {
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "/bff/admin/file_chunk/multipart/part", "")).isTrue();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "/api/bff/admin/file_chunk/multipart/part", "/api")).isTrue();
    }

    /**
     * 相邻路径、方法无关的其他路径不命中。
     */
    @Test
    void rejectsAdjacentPaths() {
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "/bff/admin/file_chunk/multipart/init", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(
                "/bff/admin/file_chunk/multipart/part/extra", "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload(null, "")).isFalse();
        assertThat(BffPartUploadPathPolicy.isPartUpload("/bff/admin/file_chunk", "")).isFalse();
    }
}
