package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Data;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrder;

/**
 * 工单 SQL 执行前置准备结果。
 *
 * <p>承载 prepareExecution 已校验的工单与数据源快照，供 executePrepared 复用，
 * 避免"同一请求内重复查询同一业务对象"（工程约束：单次可信读取构造快照）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class WorkOrderExecutionPreparation {

    /**
     * 已校验存在的工单（状态非执行成功、数据库编码非空）。
     */
    private WorkOrder workOrder;

    /**
     * 已校验存在的数据源配置。
     */
    private DatasourceConfig datasourceConfig;
}
