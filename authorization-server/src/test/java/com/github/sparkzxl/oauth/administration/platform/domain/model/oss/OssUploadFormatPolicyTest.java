package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * OSS附件格式规范化边界测试。
 *
 * @author zhouxinlei
 * @since 2026-10-21
 */
class OssUploadFormatPolicyTest {

    @Test
    void normalizeAcceptsCustomExtensionsAndCanonicalizesInput() {
        assertThat(
                OssUploadFormatPolicy.normalize(
                        Arrays.asList(".CSV", "pdf", "PDF", " txt ")))
                .containsExactly("csv", "pdf", "txt");
    }

    @Test
    void customExtensionMustMatchCanonicalSnapshotContract() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> OssUploadFormatPolicy.normalize(Collections.singletonList("a.b")))
                .withMessage("附件格式必须为1-16位小写字母或数字");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> OssUploadFormatPolicy.normalize(Collections.singletonList("a/b")))
                .withMessage("附件格式必须为1-16位小写字母或数字");
        assertThatIllegalArgumentException()
                .isThrownBy(
                        () ->
                                OssUploadFormatPolicy.normalize(
                                        Collections.singletonList("abcdefghijklmnopq")))
                .withMessage("附件格式必须为1-16位小写字母或数字");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> OssUploadFormatPolicy.normalize(Arrays.asList("pdf", null)))
                .withMessage("附件格式必须为1-16位小写字母或数字");
    }

    @Test
    void scriptAndExecutableExtensionsAreAlwaysRefused() {
        for (String extension : Arrays.asList("js", "sh", "bat", "ps1", "php", ".HTML", "SVG")) {
            assertThatIllegalArgumentException()
                    .isThrownBy(
                            () ->
                                    OssUploadFormatPolicy.normalize(
                                            Collections.singletonList(extension)))
                    .withMessage("脚本和可执行附件格式不允许配置");
            assertThat(
                    OssUploadFormatPolicy.uploadAllowed(
                            extension.toLowerCase(Locale.ROOT),
                            Collections.singletonList(extension.toLowerCase(Locale.ROOT))))
                    .isFalse();
        }
        assertThat(
                OssUploadFormatPolicy.uploadAllowed(
                        "csv", Collections.singletonList("csv")))
                .isTrue();
    }

    @Test
    void uniqueFormatCountHasSnapshotLimit() {
        String[] values = new String[33];
        for (int i = 0; i < values.length; i++) {
            values[i] = String.format("f%02d", i);
        }

        assertThatIllegalArgumentException()
                .isThrownBy(() -> OssUploadFormatPolicy.normalize(Arrays.asList(values)))
                .withMessage("附件格式数量不能超过32个");
    }
}
