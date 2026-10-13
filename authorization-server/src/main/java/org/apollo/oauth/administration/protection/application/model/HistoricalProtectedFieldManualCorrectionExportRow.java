package org.apollo.oauth.administration.protection.application.model;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.ContentRowHeight;
import com.alibaba.excel.annotation.write.style.ContentStyle;
import com.alibaba.excel.annotation.write.style.HeadFontStyle;
import com.alibaba.excel.annotation.write.style.HeadRowHeight;
import com.alibaba.excel.annotation.write.style.HeadStyle;
import com.alibaba.excel.enums.BooleanEnum;
import com.alibaba.excel.enums.poi.BorderStyleEnum;
import com.alibaba.excel.enums.poi.FillPatternTypeEnum;
import com.alibaba.excel.enums.poi.HorizontalAlignmentEnum;
import com.alibaba.excel.enums.poi.VerticalAlignmentEnum;
import java.io.Serializable;
import lombok.Data;

/**
 * <p>
 * 历史迁移人工修正清单的 Excel 导出行。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-03 09:50:11
 */
// POI 索引颜色：30 为皇家蓝、9 为白色；注解值必须是常量。

/**
 * 历史保护字段人工修正导出Row。
 *
 * @author zhouxinlei
 * @since 2026-09-03
 */
@ColumnWidth(20)
@HeadRowHeight(24)
@ContentRowHeight(20)
@HeadStyle(
        fillPatternType = FillPatternTypeEnum.SOLID_FOREGROUND,
        fillForegroundColor = 30,
        horizontalAlignment = HorizontalAlignmentEnum.CENTER,
        verticalAlignment = VerticalAlignmentEnum.CENTER,
        borderLeft = BorderStyleEnum.THIN,
        borderRight = BorderStyleEnum.THIN,
        borderTop = BorderStyleEnum.THIN,
        borderBottom = BorderStyleEnum.THIN
)
@HeadFontStyle(
        fontName = "微软雅黑",
        fontHeightInPoints = 12,
        bold = BooleanEnum.TRUE,
        color = 9
)
@ContentStyle(
        fillPatternType = FillPatternTypeEnum.SOLID_FOREGROUND,
        fillForegroundColor = 9,
        horizontalAlignment = HorizontalAlignmentEnum.LEFT,
        verticalAlignment = VerticalAlignmentEnum.CENTER,
        wrapped = BooleanEnum.TRUE,
        borderLeft = BorderStyleEnum.THIN,
        borderRight = BorderStyleEnum.THIN,
        borderTop = BorderStyleEnum.THIN,
        borderBottom = BorderStyleEnum.THIN
)
@Data
public class HistoricalProtectedFieldManualCorrectionExportRow implements Serializable {

    private static final long serialVersionUID = -6498254538757874644L;
    @ExcelProperty("租户ID")
    private final String tenantId;

    @ExcelProperty("主体类型")
    private final String ownerType;

    @ColumnWidth(32)
    @ExcelProperty("主体名称")
    private final String ownerName;

    @ExcelProperty("主体ID")
    private final String ownerId;

    @ColumnWidth(32)
    @ExcelProperty("保护字段编码")
    private final String fieldCode;

    @ExcelProperty("源记录ID")
    private final String recordId;

    @ExcelProperty("原因码")
    private final String reasonCode;

    @ExcelProperty("状态")
    private final String status;

    @ColumnWidth(22)
    @ExcelProperty("清空时间")
    private final String clearedAt;

}
