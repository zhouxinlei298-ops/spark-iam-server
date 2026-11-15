package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.Locale;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import lombok.Getter;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadFormatPolicy;
import org.springframework.stereotype.Component;

/**
 * 流式回读计算摘要并解析实际类型；临时文件不包含客户端路径。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Component
public class OssUploadContentVerifier {

    /**
     * 校验文件名并匹配冻结的扩展名白名单。
     *
     * @param name    原始文件名，不允许路径和控制字符
     * @param formats 冻结的文件扩展名白名单
     * @return 已批准的规范化扩展名
     */
    public String extension(String name, Collection<String> formats) {
        if (name == null
                || name.length() > 255
                || name.indexOf('/') >= 0
                || name.indexOf('\\') >= 0
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new RejectedException(OssErrorCodeEnum.INVALID_FILE_NAME.getCode());
        }
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!OssUploadFormatPolicy.uploadAllowed(extension, formats)) {
            throw new RejectedException(OssErrorCodeEnum.FILE_FORMAT_FORBIDDEN.getCode());
        }
        return extension;
    }

    /**
     * 流式校验大小、摘要和真实文件内容，校验后同步消费临时文件。
     *
     * @param input    需要验证的完整对象字节流
     * @param name     原始文件名，不允许路径和控制字符
     * @param formats  冻结的文件扩展名白名单
     * @param expected 声明的完整对象字节数
     * @return 实际检测类型、完整字节数与SHA-256摘要
     */
    public Result verify(
            InputStream input, String name, Collection<String> formats, long expected) {
        return verify(input, name, formats, expected, path -> {
        });
    }

    /**
     * 流式校验大小、摘要和真实文件内容，校验后同步消费临时文件。
     *
     * @param input           需要验证的完整对象字节流
     * @param name            原始文件名，不允许路径和控制字符
     * @param formats         冻结的文件扩展名白名单
     * @param expected        声明的完整对象字节数
     * @param verifiedContent 真实内容校验通过后同步消费临时文件的回调
     * @return 实际检测类型、完整字节数与SHA-256摘要
     */
    public Result verify(
            InputStream input,
            String name,
            Collection<String> formats,
            long expected,
            Consumer<Path> verifiedContent) {
        String extension = extension(name, formats);
        if (input == null || expected <= 0) {
            throw new RejectedException(OssErrorCodeEnum.INVALID_FILE_SIZE.getCode());
        }
        Path temporary = null;
        try {
            temporary = Files.createTempFile("apollo-oss-verify-", ".bin");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long size = 0;
            try (OutputStream output = Files.newOutputStream(temporary)) {
                byte[] bytes = new byte[65536];
                int count;
                while ((count = input.read(bytes)) != -1) {
                    if (count == 0) {
                        continue;
                    }
                    size = Math.addExact(size, count);
                    if (size > expected) {
                        throw new RejectedException(OssErrorCodeEnum.ACTUAL_SIZE_MISMATCH.getCode());
                    }
                    digest.update(bytes, 0, count);
                    output.write(bytes, 0, count);
                }
            }
            if (size != expected) {
                throw new RejectedException(OssErrorCodeEnum.ACTUAL_SIZE_MISMATCH.getCode());
            }
            byte[] header = new byte[64];
            try (InputStream source = Files.newInputStream(temporary)) {
                int offset = 0, n;
                while (offset < header.length
                        && (n = source.read(header, offset, header.length - offset)) > 0) {
                    offset += n;
                }
            }
            String media;
            if (Arrays.asList("xls", "xlsx", "doc", "docx").contains(extension)) {
                media = OssOfficeContentVerifier.verify(temporary, extension);
            } else if (extension.equals("pdf")) {
                if (header[0] != '%'
                        || header[1] != 'P'
                        || header[2] != 'D'
                        || header[3] != 'F'
                        || header[4] != '-') {
                    throw new RejectedException(OssErrorCodeEnum.CONTENT_TYPE_MISMATCH.getCode());
                }
                try (PDDocument pdf =
                             PDDocument.load(
                                     temporary.toFile(), MemoryUsageSetting.setupTempFileOnly())) {
                    if (pdf.isEncrypted()
                            || pdf.getNumberOfPages() < 1
                            || pdf.getDocumentCatalog()
                            .getCOSObject()
                            .containsKey(COSName.OPEN_ACTION)
                            || pdf.getDocumentCatalog().getCOSObject().containsKey(COSName.AA)) {
                        throw new RejectedException(OssErrorCodeEnum.UNSAFE_PDF.getCode());
                    }
                    for (COSObject object : pdf.getDocument().getObjects()) {
                        COSBase value = object.getObject();
                        if (value instanceof COSDictionary) {
                            COSDictionary dictionary = (COSDictionary) value;
                            if (dictionary.containsKey(COSName.JS)
                                    || dictionary.containsKey(COSName.getPDFName("XFA"))) {
                                throw new RejectedException(OssErrorCodeEnum.UNSAFE_PDF.getCode());
                            }
                            String action = dictionary.getNameAsString(COSName.S);
                            if (Arrays.asList(
                                            "JavaScript",
                                            "Launch",
                                            "SubmitForm",
                                            "ImportData",
                                            "GoToR",
                                            "RichMedia")
                                    .contains(action)) {
                                throw new RejectedException(OssErrorCodeEnum.UNSAFE_PDF.getCode());
                            }
                        }
                    }
                    PDDocumentNameDictionary names = pdf.getDocumentCatalog().getNames();
                    if (names != null
                            && (names.getJavaScript() != null
                            || names.getEmbeddedFiles() != null)) {
                        throw new RejectedException(OssErrorCodeEnum.UNSAFE_PDF.getCode());
                    }
                }
                media = "application/pdf";
            } else if (OssUploadFormatPolicy.parsable(extension)) {
                String actual =
                        (header[0] == (byte) 0xff
                                && header[1] == (byte) 0xd8
                                && header[2] == (byte) 0xff)
                                ? "jpeg"
                                : startsWith(
                                header,
                                new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10})
                                  ? "png"
                                  : header[0] == 'G'
                                && header[1] == 'I'
                                && header[2] == 'F'
                                && header[3] == '8'
                                    ? "gif"
                                    : "";
                if (!(extension.equals(actual)
                        || extension.equals("jpg") && actual.equals("jpeg"))) {
                    throw new RejectedException(OssErrorCodeEnum.CONTENT_TYPE_MISMATCH.getCode());
                }
                try (ImageInputStream image = ImageIO.createImageInputStream(temporary.toFile())) {
                    Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
                    if (!readers.hasNext()) {
                        throw new RejectedException(OssErrorCodeEnum.INVALID_IMAGE.getCode());
                    }
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(image);
                        int frames = reader.getNumImages(true);
                        long totalPixels = 0;
                        for (int frame = 0; frame < frames; frame++) {
                            totalPixels =
                                    Math.addExact(
                                            totalPixels,
                                            Math.multiplyExact(
                                                    (long) reader.getWidth(frame),
                                                    reader.getHeight(frame)));
                            // 消费端解析资源上限，不写入平台格式策略。
                            if (totalPixels > 40000000L || reader.read(frame) == null) {
                                throw new RejectedException(OssErrorCodeEnum.IMAGE_RESOURCE_LIMIT.getCode());
                            }
                        }
                        if (frames < 1) {
                            throw new RejectedException(OssErrorCodeEnum.INVALID_IMAGE.getCode());
                        }
                    } finally {
                        reader.dispose();
                    }
                }
                media = "image/" + actual;
            } else {
                // 自定义扩展名没有协议内内容解析器；只保留大小、摘要与配置白名单校验。
                if (containsExecutableOrScriptSignature(header)) {
                    throw new RejectedException(OssErrorCodeEnum.UNSAFE_CONTENT.getCode());
                }
                media = "application/octet-stream";
            }
            StringBuilder hex = new StringBuilder();
            for (byte value : digest.digest()) {
                hex.append(String.format(Locale.ROOT, "%02x", value & 255));
            }
            try {
                verifiedContent.accept(temporary);
            } catch (RuntimeException e) {
                throw new PromotionFailedException(e);
            }
            return new Result(size, hex.toString(), media, extension);
        } catch (PromotionFailedException | RejectedException e) {
            throw e;
        } catch (Exception e) {
            throw new RejectedException(OssErrorCodeEnum.CONTENT_VERIFICATION_FAILED.getCode());
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    throw new RejectedException(OssErrorCodeEnum.TEMPORARY_CLEANUP_FAILED.getCode());
                }
            }
        }

    }

    /**
     * 初始化会话展示的媒体类型；默认格式使用解析器结果，自定义格式按通用字节流处理。
     *
     * @param extension 已批准的规范化扩展名
     * @return 媒体类型
     */
    static String mediaType(String extension) {
        return OssUploadFormatPolicy.parsable(extension)
                ? OssOfficeContentVerifier.mediaType(extension)
                : "application/octet-stream";
    }

    private static boolean containsExecutableOrScriptSignature(byte[] header) {
        return startsWith(header, new byte[]{'M', 'Z'})
                || startsWith(header, new byte[]{0x7f, 'E', 'L', 'F'})
                || startsWith(header, new byte[]{'#', '!'})
                || startsWithAsciiIgnoreCase(header, "<?php")
                || startsWithAsciiIgnoreCase(header, "<script")
                || startsWithAsciiIgnoreCase(header, "<html")
                || startsWithAsciiIgnoreCase(header, "<svg")
                || startsWithAsciiIgnoreCase(header, "<!doctype html")
                || startsWithAsciiIgnoreCase(header, "javascript:")
                || startsWith(header, new byte[]{(byte) 0xfe, (byte) 0xed, (byte) 0xfa, (byte) 0xce})
                || startsWith(header, new byte[]{(byte) 0xce, (byte) 0xfa, (byte) 0xed, (byte) 0xfe})
                || startsWith(header, new byte[]{(byte) 0xca, (byte) 0xfe, (byte) 0xba, (byte) 0xbe});
    }

    private static boolean startsWith(byte[] header, byte[] prefix) {
        if (header.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (header[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWithAsciiIgnoreCase(byte[] header, String prefix) {
        if (header.length < prefix.length()) {
            return false;
        }
        for (int index = 0; index < prefix.length(); index++) {
            byte expected = (byte) Character.toLowerCase(prefix.charAt(index));
            char actualChar = (char) (header[index] & 0xff);
            if (actualChar >= 'A' && actualChar <= 'Z') {
                actualChar = (char) (actualChar + ('a' - 'A'));
            }
            byte actual = (byte) actualChar;
            if (actual != expected) {
                return false;
            }
        }
        return true;
    }

    /**
     * 真实内容验证结果，摘要基于完整字节流计算。
     *
     * @author zhouxinlei
     * @see OssUploadContentVerifier
     * @since 2026-10-07
     */
    @Getter
    public static final class Result {

        private final long size;

        private final String sha256, mediaType, extension;

        Result(long size, String sha256, String mediaType, String extension) {
            this.size = size;
            this.sha256 = sha256;
            this.mediaType = mediaType;
            this.extension = extension;
        }
    }

    /**
     * 内容校验通过后对象写入失败，可由会话重试恢复。
     *
     * @author zhouxinlei
     * @see OssUploadContentVerifier
     * @since 2026-10-07
     */
    public static class PromotionFailedException extends RuntimeException {

        /**
         * 保留对象晋升失败的原因，供上传清理流程判断责任。
         *
         * @param cause 供应商晋升操作失败原因
         */
        public PromotionFailedException(RuntimeException cause) {
            super(OssErrorCodeEnum.VERIFIED_OBJECT_PROMOTION_FAILED.getCode(), cause);
        }
    }

    /**
     * 上传内容、声明或会话校验失败。
     *
     * <p>异常消息是稳定错误码加中文说明，不携带文件名或文件内容；
     * {@link #getCode()} 是接口响应和持久化使用的稳定错误码。</p>
     *
     * @author zhouxinlei
     * @see OssUploadContentVerifier
     * @since 2026-10-07
     */
    public static class RejectedException extends IllegalArgumentException {

        private final String code;

        /**
         * 记录内容校验失败码，不包含原始文件内容。
         *
         * @param code 受控的内容识别拒绝码
         */
        public RejectedException(String code) {
            super(describe(code));
            this.code = code;
        }

        /**
         * 获取受控错误码。
         *
         * @return 字符串结果
         */
        public String getCode() {
            return code;
        }

        private static String describe(String code) {
            for (OssErrorCodeEnum value : OssErrorCodeEnum.values()) {
                if (value.getCode().equals(code)) {
                    return code + ": " + value.getDescription();
                }
            }
            return code;
        }
    }
}
