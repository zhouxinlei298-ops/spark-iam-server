package com.github.sparkzxl.oauth.administration.platform.interfaces;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpRange;

/**
 * HTTP单区间下载适配；应用及存储端口不依赖Servlet协议。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
final class OssDownloadResponses {

    private OssDownloadResponses() {
    }

    /**
     * 写出附件下载响应（attachment 语义，浏览器触发下载）。
     *
     * @param info 附件可信信息
     * @param input 字节流
     * @param request HTTP请求
     * @param response HTTP响应
     */
    static void write(
            OssDownloadInfo info,
            InputStream input,
            HttpServletRequest request,
            HttpServletResponse response) {
        write(info, input, request, response, false);
    }

    /**
     * 写出附件内联访问响应（inline 语义，供图片/PDF 预览，支持 Range）。
     *
     * @param info 附件可信信息
     * @param input 字节流
     * @param request HTTP请求
     * @param response HTTP响应
     */
    static void writeInline(
            OssDownloadInfo info,
            InputStream input,
            HttpServletRequest request,
            HttpServletResponse response) {
        write(info, input, request, response, true);
    }

    /**
     * 按处置语义写出单区间附件响应；支持 Range 206 与越界 416。
     *
     * @param info     附件可信信息
     * @param input    字节流
     * @param request  HTTP请求
     * @param response HTTP响应
     * @param inline   true 为内联预览语义，false 为附件下载语义
     */
    private static void write(
            OssDownloadInfo info,
            InputStream input,
            HttpServletRequest request,
            HttpServletResponse response,
            boolean inline) {
        long size = info.getSize(), start = 0, end = size - 1;
        String range = request.getHeader("Range");
        response.setHeader("Accept-Ranges", "bytes");
        if (range != null) {
            try {
                List<HttpRange> ranges = HttpRange.parseRanges(range);
                if (ranges.size() != 1) {
                    throw new IllegalArgumentException();
                }
                start = ranges.get(0).getRangeStart(size);
                end = ranges.get(0).getRangeEnd(size);
                if (start < 0 || start >= size || end < start || end >= size) {
                    throw new IllegalArgumentException();
                }
                response.setStatus(206);
                response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + size);
            } catch (IllegalArgumentException e) {
                response.setStatus(416);
                response.setHeader("Content-Range", "bytes */" + size);
                return;
            }
        }
        response.setContentType(
                info.getMediaType() == null ? "application/octet-stream" : info.getMediaType());
        ContentDisposition disposition =
                (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                        .filename(info.getFileName(), StandardCharsets.UTF_8)
                        .build();
        response.setHeader("Content-Disposition", disposition.toString());
        response.setContentLengthLong(end - start + 1);
        try {
            long skip = start;
            while (skip > 0) {
                long skipped = input.skip(skip);
                if (skipped > 0) {
                    skip -= skipped;
                } else {
                    if (input.read() == -1) {
                        throw new EOFException("附件大小发生变化");
                    }
                    skip--;
                }
            }
            long remaining = end - start + 1;
            byte[] bytes = new byte[65536];
            OutputStream output = response.getOutputStream();
            while (remaining > 0) {
                int count = input.read(bytes, 0, (int) Math.min(bytes.length, remaining));
                if (count < 0) {
                    throw new EOFException("附件大小发生变化");
                }
                if (count == 0) {
                    continue;
                }
                output.write(bytes, 0, count);
                remaining -= count;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("附件传输失败", e);
        }
    }
}
