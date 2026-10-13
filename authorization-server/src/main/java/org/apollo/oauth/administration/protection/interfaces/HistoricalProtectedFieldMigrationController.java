package org.apollo.oauth.administration.protection.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationResult;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldManualCorrectionExportService;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldMigrationTrigger;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 历史受保护字段迁移的运维接口。
 *
 * <p>端点只接受显式触发，不提供定时任务语义。响应是本周期聚合统计，不包含任何历史业务值、
 * 密文、掩码或精确索引。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ResponseResult
@RestController
@RequestMapping("/admin/protection/historical-migration")
@Api(tags = {"历史受保护字段迁移运维"})
@RequiredArgsConstructor
public class HistoricalProtectedFieldMigrationController {

    private final HistoricalProtectedFieldMigrationTrigger trigger;
    private final HistoricalProtectedFieldManualCorrectionExportService manualCorrectionExportService;

    /**
     * 手动执行一个受锁保护的迁移周期；请求无参数，避免任意字段或任意记录定向读取。
     *
     * @return 处理结果
     */
    @ApiOperation(value = "手动执行历史受保护字段迁移", httpMethod = "POST",
            response = HistoricalProtectedFieldMigrationResult.class)
    @HttpRequestLog(value = "手动执行历史受保护字段迁移")
    @PostMapping("/execute")
    public HistoricalProtectedFieldMigrationResult execute() {
        return trigger.executeOnce();
    }

    /**
     * 下载尚未处理的记录级人工修正和字段级迁移失败清单；文件不包含敏感值或异常详情。
     *
     * @param response HTTP 响应
     */
    @ApiOperation(value = "下载历史迁移人工修正清单", httpMethod = "POST")
    @HttpRequestLog(value = "下载历史迁移人工修正清单")
    @PostMapping(value = "/manual-corrections/download",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public void downloadManualCorrections(HttpServletResponse response) {
        manualCorrectionExportService.exportPending(response);
    }
}
