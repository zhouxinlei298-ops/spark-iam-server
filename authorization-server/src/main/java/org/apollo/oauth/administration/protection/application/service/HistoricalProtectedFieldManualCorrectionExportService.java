package org.apollo.oauth.administration.protection.application.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import java.io.IOException;
import java.io.OutputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldManualCorrectionExportRow;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationFailureExportRow;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.migration.failure.repository.HistoricalProtectedFieldMigrationFailureRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;
import org.springframework.stereotype.Service;

/**
 * 导出历史迁移待处理清单。
 *
 * <p>导出文件包含记录级人工修正和字段级迁移失败两个工作表，只包含定位信息及处理状态，绝不包含
 * 被清空前的字段值、异常详情或任何保护派生值。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-17 16:20:00
 */
@Service
public class HistoricalProtectedFieldManualCorrectionExportService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository;
    private final HistoricalProtectedFieldMigrationFailureRepository failureRepository;

    /**
     * 创建待处理清单导出服务。
     *
     * @param manualCorrectionRepository 人工修正清单仓储
     * @param failureRepository          失败Repository参数
     */
    public HistoricalProtectedFieldManualCorrectionExportService(HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository,
                                                                 HistoricalProtectedFieldMigrationFailureRepository failureRepository) {
        this.manualCorrectionRepository = manualCorrectionRepository;
        this.failureRepository = failureRepository;
    }

    /**
     * 将全部待处理记录导出为 XLSX 文件。
     *
     * @param response HTTP 响应
     */
    public void exportPending(HttpServletResponse response) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=historical-protected-field-manual-corrections.xlsx");
        List<HistoricalProtectedFieldManualCorrection> corrections = manualCorrectionRepository.listPending();
        List<HistoricalProtectedFieldManualCorrectionExportRow> rows = new ArrayList<>(corrections.size());
        for (HistoricalProtectedFieldManualCorrection correction : corrections) {
            rows.add(new HistoricalProtectedFieldManualCorrectionExportRow(
                    excelText(correction.getTenantId()),
                    excelText(correction.getOwnerType()),
                    excelText(correction.getOwnerName()),
                    excelText(correction.getOwnerId()),
                    excelText(correction.getFieldCode()),
                    excelText(correction.getRecordId()),
                    excelText(correction.getReasonCode()),
                    excelText(correction.getStatus()),
                    excelText(correction.getClearedAt() == null ? null : DATE_TIME_FORMATTER.format(correction.getClearedAt()))));
        }
        List<HistoricalProtectedFieldMigrationFailure> failures = failureRepository.listPending();
        List<HistoricalProtectedFieldMigrationFailureExportRow> failureRows = new ArrayList<>(failures.size());
        for (HistoricalProtectedFieldMigrationFailure failure : failures) {
            failureRows.add(new HistoricalProtectedFieldMigrationFailureExportRow(
                    excelText(failure.getOwnerType()), excelText(failure.getFieldCode()), excelText(failure.getReasonCode()),
                    excelText(failure.getStatus()),
                    excelText(failure.getLastFailedAt() == null ? null : DATE_TIME_FORMATTER.format(failure.getLastFailedAt()))));
        }
        try {
            OutputStream outputStream = response.getOutputStream();
            try (ExcelWriter writer = EasyExcel.write(outputStream).build()) {
                WriteSheet correctionSheet = EasyExcel.writerSheet("人工修正清单")
                        .head(HistoricalProtectedFieldManualCorrectionExportRow.class).build();
                writer.write(rows, correctionSheet);
                WriteSheet failureSheet = EasyExcel.writerSheet("字段迁移失败")
                        .head(HistoricalProtectedFieldMigrationFailureExportRow.class).build();
                writer.write(failureRows, failureSheet);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("historical migration manual correction export failed", ex);
        }
    }

    private String excelText(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return text;
    }
}
