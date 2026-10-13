package org.apollo.oauth.administration.protection.application.service;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.migration.failure.repository.HistoricalProtectedFieldMigrationFailureRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 历史保护字段人工修正导出服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
class HistoricalProtectedFieldManualCorrectionExportServiceTest {

    @Test
    void exportsResolvedUserAndOrganizationNamesWithoutSensitiveValue() throws Exception {
        HistoricalProtectedFieldManualCorrectionRepository repository = mock(
                HistoricalProtectedFieldManualCorrectionRepository.class);
        HistoricalProtectedFieldMigrationFailureRepository failureRepository = mock(
                HistoricalProtectedFieldMigrationFailureRepository.class);
        when(repository.listPending()).thenReturn(Arrays.asList(
                new HistoricalProtectedFieldManualCorrection().setTenantId("tenant-a").setOwnerType("USER")
                        .setOwnerName("=alice").setOwnerId(10L).setFieldCode("USER_PHONE").setRecordId(20L)
                        .setReasonCode("VALUE_FORMAT_INVALID").setStatus("PENDING")
                        .setClearedAt(LocalDateTime.of(2026, 8, 20, 9, 0)),
                new HistoricalProtectedFieldManualCorrection().setTenantId("tenant-a").setOwnerType("ORGANIZATION")
                        .setOwnerName("华东组织").setOwnerId(11L).setFieldCode("ORGANIZATION_CONTACT_PHONE").setRecordId(21L)
                        .setReasonCode("VALUE_FORMAT_INVALID").setStatus("PENDING")
                        .setClearedAt(LocalDateTime.of(2026, 8, 20, 9, 1)),
                new HistoricalProtectedFieldManualCorrection().setTenantId("tenant-a")
                        .setOwnerType("ENTERPRISE_SUBJECT").setOwnerName("测试企业").setOwnerId(12L)
                        .setFieldCode("OPEN_BANK_ACCOUNT").setRecordId(22L)
                        .setReasonCode("VALUE_FORMAT_INVALID").setStatus("PENDING")));
        when(failureRepository.listPending()).thenReturn(Collections.singletonList(
                new HistoricalProtectedFieldMigrationFailure().setOwnerType("ORGANIZATION")
                        .setFieldCode("ORGANIZATION_CONTACT_PHONE").setReasonCode("MIGRATION_FIELD_EXECUTION_FAILED")
                        .setStatus("PENDING").setLastFailedAt(LocalDateTime.of(2026, 9, 8, 10, 0))));

        MockHttpServletResponse response = new MockHttpServletResponse();
        new HistoricalProtectedFieldManualCorrectionExportService(repository, failureRepository).exportPending(response);

        byte[] content = response.getContentAsByteArray();
        assertThat(content).startsWith(new byte[]{'P', 'K'});
        assertThat(response.getContentType())
                .isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(response.getHeader("Content-Disposition")).contains("manual-corrections.xlsx");

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            XSSFSheet sheet = workbook.getSheetAt(0);
            assertThat(workbook.getSheetName(0)).isEqualTo("人工修正清单");
            assertThat(cell(sheet, 0, 2)).isEqualTo("主体名称");
            assertThat(cell(sheet, 1, 1)).isEqualTo("USER");
            assertThat(cell(sheet, 1, 2)).isEqualTo("'=alice");
            assertThat(cell(sheet, 2, 2)).isEqualTo("华东组织");
            assertThat(cell(sheet, 1, 4)).isEqualTo("USER_PHONE");
            assertThat(cell(sheet, 2, 4)).isEqualTo("ORGANIZATION_CONTACT_PHONE");
            assertThat(cell(sheet, 3, 1)).isEqualTo("ENTERPRISE_SUBJECT");
            assertThat(cell(sheet, 3, 2)).isEqualTo("测试企业");
            assertThat(cell(sheet, 3, 4)).isEqualTo("OPEN_BANK_ACCOUNT");
            assertThat(cell(sheet, 3, 6)).isEqualTo("VALUE_FORMAT_INVALID");
            assertThat(cell(sheet, 3, 7)).isEqualTo("PENDING");
            assertThat(cell(sheet, 3, 8)).isEmpty();
            assertThat(visibleText(sheet)).doesNotContain("原始值").doesNotContain("ciphertext");

            assertThat(sheet.getColumnWidth(0)).isEqualTo(20 * 256);
            assertThat(sheet.getColumnWidth(2)).isEqualTo(32 * 256);
            assertThat(sheet.getColumnWidth(4)).isEqualTo(32 * 256);
            assertThat(sheet.getColumnWidth(8)).isEqualTo(22 * 256);
            assertThat(sheet.getRow(0).getHeightInPoints()).isEqualTo(24);
            assertThat(sheet.getRow(1).getHeightInPoints()).isEqualTo(20);

            Cell headerCell = sheet.getRow(0).getCell(0);
            assertThat(headerCell.getCellStyle().getFillPattern()).isEqualTo(FillPatternType.SOLID_FOREGROUND);
            assertThat(headerCell.getCellStyle().getFillForegroundColor())
                    .isEqualTo(IndexedColors.ROYAL_BLUE.getIndex());
            assertThat(headerCell.getCellStyle().getBorderTop()).isEqualTo(BorderStyle.THIN);
            Font headerFont = workbook.getFontAt(headerCell.getCellStyle().getFontIndex());
            assertThat(headerFont.getBold()).isTrue();
            assertThat(headerFont.getColor()).isEqualTo(IndexedColors.WHITE.getIndex());
            assertThat(headerFont.getFontHeightInPoints()).isEqualTo((short) 12);

            Cell contentCell = sheet.getRow(1).getCell(2);
            assertThat(contentCell.getCellStyle().getFillPattern()).isEqualTo(FillPatternType.SOLID_FOREGROUND);
            assertThat(contentCell.getCellStyle().getFillForegroundColor())
                    .isEqualTo(IndexedColors.WHITE.getIndex());
            assertThat(contentCell.getCellStyle().getBorderBottom()).isEqualTo(BorderStyle.THIN);

            XSSFSheet failureSheet = workbook.getSheetAt(1);
            assertThat(workbook.getSheetName(1)).isEqualTo("字段迁移失败");
            assertThat(cell(failureSheet, 0, 0)).isEqualTo("主体类型");
            assertThat(cell(failureSheet, 1, 0)).isEqualTo("ORGANIZATION");
            assertThat(cell(failureSheet, 1, 1)).isEqualTo("ORGANIZATION_CONTACT_PHONE");
            assertThat(cell(failureSheet, 1, 2)).isEqualTo("MIGRATION_FIELD_EXECUTION_FAILED");
            assertThat(cell(failureSheet, 1, 3)).isEqualTo("PENDING");
            assertThat(visibleText(failureSheet)).doesNotContain("Exception").doesNotContain("ciphertext");
        }
    }

    private String cell(XSSFSheet sheet, int rowIndex, int columnIndex) {
        Row row = sheet.getRow(rowIndex);
        Cell cell = row.getCell(columnIndex);
        assertThat(cell.getCellType()).isEqualTo(CellType.STRING);
        return cell.getStringCellValue();
    }

    private String visibleText(XSSFSheet sheet) {
        StringBuilder text = new StringBuilder();
        for (Row row : sheet) {
            for (Cell cell : row) {
                text.append(cell.getStringCellValue()).append('\n');
            }
        }
        return text.toString();
    }
}
