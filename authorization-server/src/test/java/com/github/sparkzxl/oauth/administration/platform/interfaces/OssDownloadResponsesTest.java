package com.github.sparkzxl.oauth.administration.platform.interfaces;

import java.io.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.*;

/**
 * 下载HTTP适配的完整响应、单区间、非法范围及流异常边界。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssDownloadResponsesTest {
    private final byte[] bytes = "0123456789".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private final OssDownloadInfo info =
            new OssDownloadInfo("报告.pdf", bytes.length, "application/pdf");

    @Test
    void fullDownloadPreservesActualContentAndUtf8Filename() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        OssDownloadResponses.write(
                info, new ByteArrayInputStream(bytes), new MockHttpServletRequest(), response);
        assertThat(response.getContentAsByteArray()).isEqualTo(bytes);
        assertThat(response.getHeader("Content-Length")).isEqualTo(String.valueOf(bytes.length));
        assertThat(response.getHeader("Content-Disposition")).contains("filename*");
    }

    @Test
    void explicitAndSuffixRangesReturnRequestedBytes() throws Exception {
        for (String range : new String[]{"bytes=2-4", "bytes=-3"}) {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Range", range);
            MockHttpServletResponse response = new MockHttpServletResponse();
            OssDownloadResponses.write(info, new ByteArrayInputStream(bytes), request, response);
            assertThat(response.getStatus()).isEqualTo(206);
            assertThat(response.getContentAsString())
                    .isEqualTo(range.equals("bytes=2-4") ? "234" : "789");
            assertThat(response.getHeader("Content-Range")).endsWith("/10");
        }
    }

    @Test
    void invalidOrMultipleRangesReturn416WithoutReadingSource() {
        for (String range : new String[]{"bytes=99-100", "bytes=1-2,4-5", "garbage"}) {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Range", range);
            MockHttpServletResponse response = new MockHttpServletResponse();
            OssDownloadResponses.write(
                    info,
                    new InputStream() {
                        public int read() {
                            throw new AssertionError("invalid range must not consume bytes");
                        }
                    },
                    request,
                    response);
            assertThat(response.getStatus()).isEqualTo(416);
            assertThat(response.getHeader("Content-Range")).isEqualTo("bytes */10");
        }
    }

    @Test
    void unexpectedEndOfStreamCannotBeReportedAsCompleteDownload() {
        assertThatThrownBy(
                () ->
                        OssDownloadResponses.write(
                                info,
                                new ByteArrayInputStream(new byte[1]),
                                new MockHttpServletRequest(),
                                new MockHttpServletResponse()))
                .isInstanceOf(UncheckedIOException.class);
    }
}
