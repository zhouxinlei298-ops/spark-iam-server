package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 实际字节、声明大小、后缀与格式规则的交叉校验。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssUploadContentVerifierTest {
    private final OssUploadContentVerifier verifier = new OssUploadContentVerifier();

    @Test
    void officeDocumentsAreParsedAndReportTheirActualMediaTypes() throws Exception {
        for (String extension : Arrays.asList("xls", "xlsx", "docx")) {
            byte[] bytes = office(extension);
            assertThat(
                    verify(
                            bytes,
                            "file." + extension,
                            Arrays.asList(extension),
                            bytes.length)
                            .getMediaType())
                    .isEqualTo(OssOfficeContentVerifier.mediaType(extension));
        }
    }

    @Test
    void renamedAndCorruptOfficeContainersAreRejected() throws Exception {
        byte[] spreadsheet = office("xlsx");
        assertThatThrownBy(
                () ->
                        verify(
                                spreadsheet,
                                "file.docx",
                                Arrays.asList("docx"),
                                spreadsheet.length))
                .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        byte[] legacySpreadsheet = office("xls");
        assertThatThrownBy(
                () ->
                        verify(
                                legacySpreadsheet,
                                "file.doc",
                                Arrays.asList("doc"),
                                legacySpreadsheet.length))
                .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        for (String extension : Arrays.asList("xls", "xlsx", "doc", "docx")) {
            byte[] bytes = new byte[]{80, 75, 3, 4, 0, 0, 0, 0};
            assertThatThrownBy(
                    () ->
                            verify(
                                    bytes,
                                    "file." + extension,
                                    Arrays.asList(extension),
                                    bytes.length))
                    .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        }
    }

    @Test
    void officeArchiveWithMacroPayloadIsRejected() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(output)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("word/vbaProject.bin"));
            zip.write(new byte[]{1, 2, 3});
            zip.closeEntry();
        }
        byte[] bytes = output.toByteArray();
        assertThatThrownBy(() -> verify(bytes, "file.docx", Arrays.asList("docx"), bytes.length))
                .hasMessage("CONTENT_TYPE_MISMATCH: 实际类型不匹配");
    }

    static byte[] office(String extension) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (extension.equals("docx")) {
            try (org.apache.poi.xwpf.usermodel.XWPFDocument document =
                         new org.apache.poi.xwpf.usermodel.XWPFDocument()) {
                document.createParagraph().createRun().setText("OSS acceptance");
                document.write(output);
            }
        } else {
            try (org.apache.poi.ss.usermodel.Workbook document =
                         extension.equals("xls")
                                 ? new org.apache.poi.hssf.usermodel.HSSFWorkbook()
                                 : new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
                document.createSheet("Acceptance")
                        .createRow(0)
                        .createCell(0)
                        .setCellValue("OSS acceptance");
                document.write(output);
            }
        }
        return output.toByteArray();
    }

    static byte[] image(String type) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), type, output);
        return output.toByteArray();
    }

    @Test
    void pngProducesActualMediaTypeAndFullDigest() throws Exception {
        byte[] bytes = image("png");
        OssUploadContentVerifier.Result result =
                verify(bytes, "file.PNG", Arrays.asList("png"), bytes.length);
        assertThat(result.getMediaType()).isEqualTo("image/png");
        assertThat(result.getExtension()).isEqualTo("png");
        assertThat(result.getSha256()).hasSize(64);
        assertThat(result.getSize()).isEqualTo(bytes.length);
    }

    @Test
    void jpegAliasesRemainDistinctPolicyCodesButShareActualMediaType() throws Exception {
        byte[] bytes = image("jpeg");
        assertThat(verify(bytes, "file.jpeg", Arrays.asList("jpeg"), bytes.length).getMediaType())
                .isEqualTo("image/jpeg");
        assertThatThrownBy(() -> verify(bytes, "file.jpg", Arrays.asList("jpeg"), bytes.length))
                .hasMessage("FILE_FORMAT_FORBIDDEN: 格式不允许");
    }

    @Test
    void forgedExtensionAndEmptyPolicyRefuseContent() throws Exception {
        byte[] bytes = image("png");
        assertThatThrownBy(() -> verify(bytes, "file.pdf", Arrays.asList("pdf"), bytes.length))
                .hasMessage("CONTENT_TYPE_MISMATCH: 实际类型不匹配");
        assertThatThrownBy(() -> verify(bytes, "file.png", Collections.emptyList(), bytes.length))
                .hasMessage("FILE_FORMAT_FORBIDDEN: 格式不允许");
    }

    @Test
    void configuredCustomExtensionPassesAsGenericVerifiedStream() {
        byte[] bytes = {1, 2, 3, 4};
        OssUploadContentVerifier.Result result =
                verify(bytes, "report.CSV", Arrays.asList("csv"), bytes.length);

        assertThat(result.getExtension()).isEqualTo("csv");
        assertThat(result.getMediaType()).isEqualTo("application/octet-stream");
        assertThat(result.getSha256()).hasSize(64);
    }

    @Test
    void customUploadContainingExecutableOrScriptContentIsRefused() {
        for (byte[] bytes : Arrays.asList(
                "#!/bin/sh\necho attack\n".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                "<?php echo 1; ?>".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                "<script>alert(1)</script>".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                new byte[]{'M', 'Z', 0, 1})) {
            assertThatThrownBy(
                    () ->
                            verify(
                                    bytes,
                                    "payload.dat",
                                    Arrays.asList("dat"),
                                    bytes.length))
                    .hasMessage("UNSAFE_CONTENT: 附件内容不安全");
        }
    }

    @Test
    void actualShorterAndLongerThanDeclarationAreRejected() throws Exception {
        byte[] bytes = image("png");
        for (long declared : new long[]{bytes.length - 1, bytes.length + 1})
            assertThatThrownBy(() -> verify(bytes, "file.png", Arrays.asList("png"), declared))
                    .hasMessage("ACTUAL_SIZE_MISMATCH: 实际大小不匹配");
    }

    @Test
    void headerOnlyImageCannotPassParsing() {
        byte[] bytes = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        assertThatThrownBy(() -> verify(bytes, "file.png", Arrays.asList("png"), bytes.length))
                .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
    }

    @Test
    void validPdfPasses() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(output);
        }
        byte[] bytes = output.toByteArray();
        assertThat(verify(bytes, "file.pdf", Arrays.asList("pdf"), bytes.length).getMediaType())
                .isEqualTo("application/pdf");
    }

    @Test
    void encryptedAndActivePdfAreRefused() throws Exception {
        for (boolean encrypted : new boolean[]{true, false}) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (PDDocument pdf = new PDDocument()) {
                pdf.addPage(new PDPage());
                if (encrypted)
                    pdf.protect(
                            new org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                                    "test-owner",
                                    "test-user",
                                    new org.apache.pdfbox.pdmodel.encryption.AccessPermission()));
                else {
                    org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript action =
                            new org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript(
                                    "test()");
                    pdf.getDocumentCatalog().setOpenAction(action);
                }
                pdf.save(output);
            }
            byte[] bytes = output.toByteArray();
            assertThatThrownBy(() -> verify(bytes, "file.pdf", Arrays.asList("pdf"), bytes.length))
                    .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        }
    }

    @Test
    void unsafeFilenameCannotBecomeDownloadHeader() throws Exception {
        byte[] bytes = image("png");
        for (String name : Arrays.asList("../file.png", "a\r\nheader.png", "folder\\file.png"))
            assertThatThrownBy(() -> verify(bytes, name, Arrays.asList("png"), bytes.length))
                    .hasMessage("INVALID_FILE_NAME: 文件名非法");
    }

    @Test
    void uploadCallbackSeesVerifiedFileAndTemporaryFileIsRemoved() throws Exception {
        byte[] bytes = image("png");
        java.util.concurrent.atomic.AtomicReference<java.nio.file.Path> path =
                new java.util.concurrent.atomic.AtomicReference<>();
        verifier.verify(
                new ByteArrayInputStream(bytes),
                "file.png",
                Arrays.asList("png"),
                bytes.length,
                temporary -> {
                    path.set(temporary);
                    assertThat(temporary).exists();
                });
        assertThat(path.get()).doesNotExist();
    }

    @Test
    void promotionFailureRemainsRetryableAndCleansTemporaryFile() throws Exception {
        byte[] bytes = image("png");
        java.util.concurrent.atomic.AtomicReference<java.nio.file.Path> path =
                new java.util.concurrent.atomic.AtomicReference<>();
        assertThatThrownBy(
                () ->
                        verifier.verify(
                                new ByteArrayInputStream(bytes),
                                "file.png",
                                Arrays.asList("png"),
                                bytes.length,
                                temporary -> {
                                    path.set(temporary);
                                    throw new IllegalStateException("test");
                                }))
                .isInstanceOf(OssUploadContentVerifier.PromotionFailedException.class);
        assertThat(path.get()).doesNotExist();
    }

    private OssUploadContentVerifier.Result verify(
            byte[] bytes, String name, List<String> formats, long expected) {
        return verifier.verify(new ByteArrayInputStream(bytes), name, formats, expected);
    }
}
