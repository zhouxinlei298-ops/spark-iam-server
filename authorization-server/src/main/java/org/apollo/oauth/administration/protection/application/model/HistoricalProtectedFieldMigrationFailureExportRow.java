package org.apollo.oauth.administration.protection.application.model;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import java.io.Serializable;
import lombok.Data;

/**
 * 字段级迁移失败 Excel 导出行，不含异常详情或敏感值。
 *
 * @author zhouxinlei
 * @since 2026-09-08
 */
@Data
@ColumnWidth(28)
public class HistoricalProtectedFieldMigrationFailureExportRow implements Serializable {
    private static final long serialVersionUID = 1L;

    @ExcelProperty("主体类型")
    private final String ownerType;

    @ExcelProperty("保护字段编码")
    private final String fieldCode;

    @ExcelProperty("原因码")
    private final String reasonCode;

    @ExcelProperty("状态")
    private final String status;

    @ExcelProperty("最近失败时间")
    private final String lastFailedAt;
}
