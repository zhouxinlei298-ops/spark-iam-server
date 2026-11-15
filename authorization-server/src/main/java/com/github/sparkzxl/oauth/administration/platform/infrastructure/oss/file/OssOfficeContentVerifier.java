package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.poifs.filesystem.DirectoryEntry;
import org.apache.poi.poifs.filesystem.Entry;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;

/**
 * Office 容器与文档结构解析；拒绝宏、嵌入对象和超出消费端解析资源上限的容器。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
final class OssOfficeContentVerifier {

    private OssOfficeContentVerifier() {
    }

    static String verify(Path path, String extension) throws Exception {
        if (extension.equals("xlsx") || extension.equals("docx")) {
            inspectZip(path);
            try (InputStream input = Files.newInputStream(path)) {
                if (extension.equals("xlsx")) {
                    try (XSSFWorkbook document = new XSSFWorkbook(input)) {
                        if (document.getNumberOfSheets() < 1
                                || !"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"
                                .equals(document.getPackagePart().getContentType())) {
                            reject();
                        }
                    }
                } else {
                    try (XWPFDocument document = new XWPFDocument(input)) {
                        if (document.getDocument().getBody() == null
                                || !"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"
                                .equals(document.getPackagePart().getContentType())) {
                            reject();
                        }
                    }
                }
            }
        } else {
            if (Files.size(path) > 64L * 1024 * 1024) {
                reject();
            }
            try (POIFSFileSystem filesystem = new POIFSFileSystem(path.toFile(), true)) {
                inspectOle(filesystem.getRoot());
                if (extension.equals("xls")) {
                    try (HSSFWorkbook workbook = new HSSFWorkbook(filesystem)) {
                        if (workbook.getNumberOfSheets() < 1) {
                            reject();
                        }
                    }
                } else {
                    try (HWPFDocument document = new HWPFDocument(filesystem)) {
                        document.getRange().text();
                    }
                }
            }
        }
        return mediaType(extension);
    }

    static String mediaType(String extension) {
        switch (extension) {
            case "xls":
                return "application/vnd.ms-excel";
            case "xlsx":
                return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "doc":
                return "application/msword";
            case "docx":
                return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "pdf":
                return "application/pdf";
            default:
                return "image/" + (extension.equals("jpg") ? "jpeg" : extension);
        }
    }

    private static void inspectZip(Path path) throws Exception {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            int count = 0;
            long expanded = 0;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (++count > 10000
                        || entry.getSize() < 0
                        || name.contains("vbaproject")
                        || name.contains("/embeddings/")) {
                    reject();
                }
                expanded = Math.addExact(expanded, entry.getSize());
                if (expanded > 64L * 1024 * 1024) {
                    reject();
                }
            }
        }
    }

    private static void inspectOle(DirectoryEntry directory) {
        for (Entry entry : directory) {
            String name = entry.getName().toLowerCase(Locale.ROOT);
            if (name.contains("vba") || name.equals("macros") || name.equals("objectpool")) {
                reject();
            }
            if (entry.isDirectoryEntry()) {
                inspectOle((DirectoryEntry) entry);
            }
        }
    }

    private static void reject() {
        throw new OssUploadContentVerifier.RejectedException(
                OssErrorCodeEnum.CONTENT_TYPE_MISMATCH.getCode());
    }
}
