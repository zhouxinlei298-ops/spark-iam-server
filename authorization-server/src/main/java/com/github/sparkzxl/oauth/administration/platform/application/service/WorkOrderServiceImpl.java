package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.WorkOrderConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecutionPreparation;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderExecuteDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderFieldValueDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderExecuteTraceRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource.DataSourceManagerFactory.DataSourceBundle;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource.DataSourceManagerFactory;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrder;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderExecuteTrace;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderOperationTypeEnum;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 工单 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderServiceImpl implements WorkOrderService {

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderTemplateRepository workOrderTemplateRepository;
    private final WorkOrderTemplateFieldRepository workOrderTemplateFieldRepository;
    private final DatasourceConfigRepository datasourceConfigRepository;
    private final WorkOrderExecuteTraceRepository workOrderExecuteTraceRepository;
    private final DataSourceManagerFactory dataSourceManagerFactory;
    private final WorkOrderSqlBuilder sqlBuilder;
    private final WorkOrderParamValidator paramValidator;
    private final ObjectMapper objectMapper;


    /**
     * 分页条件查询
     *
     * @param workOrderDto 工单DTO对象
     * @param page 分页入参
     * @return Page<WorkOrderVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public Page<WorkOrderVO> page(Page<WorkOrder> page, WorkOrderDTO workOrderDto) {
        queryPageCheck(workOrderDto);
        WorkOrder workOrder = convertPageQueryWorkOrder(workOrderDto);
        QueryWrapper<WorkOrder> queryWrapper = new QueryWrapper<>(workOrder);
        buildPageQueryWrapper(workOrder, queryWrapper);
        queryWrapper.lambda().like(StrUtil.isNotBlank(workOrderDto.getFieldValue()), WorkOrder::getOrderParams, workOrderDto.getFieldValue());
        Page<WorkOrder> workOrderPage = workOrderRepository.page(page, queryWrapper);
        return enhancePageResult(convertWorkOrderVoPage(workOrderPage));
    }

    /**
     * 分页条件检查
     *
     * @param workOrderDto 工单DTO对象
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void queryPageCheck(WorkOrderDTO workOrderDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param workOrderDto 工单DTO对象
     * @return WorkOrder
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private WorkOrder convertPageQueryWorkOrder(WorkOrderDTO workOrderDto) {
        return WorkOrderConvert.INSTANCE.convertWorkOrder(workOrderDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param workOrder 工单
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildPageQueryWrapper(WorkOrder workOrder, QueryWrapper<WorkOrder> queryWrapper) {
        queryWrapper.lambda().orderByDesc(WorkOrder::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param workOrderVoPage 分页显示VO
     * @return Page<WorkOrder>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private Page<WorkOrderVO> enhancePageResult(Page<WorkOrderVO> workOrderVoPage) {
        if (CollectionUtils.isEmpty(workOrderVoPage.getRecords())) {
            return workOrderVoPage;
        }
        List<String> orderDataBaseList = workOrderVoPage.getRecords().stream().map(WorkOrderVO::getOrderDataBase).distinct().collect(Collectors.toList());
        List<DatasourceConfig> datasourceConfigList = datasourceConfigRepository.list(new LambdaQueryWrapper<DatasourceConfig>().in(DatasourceConfig::getCode, orderDataBaseList));
        Map<String, DatasourceConfig> datasourceConfigMap = datasourceConfigList.stream().collect(Collectors.toMap(DatasourceConfig::getCode, k -> k));
        workOrderVoPage.getRecords().forEach(workOrderVo -> {
            DatasourceConfig datasourceConfig = datasourceConfigMap.get(workOrderVo.getOrderDataBase());
            if (ObjectUtils.isNotEmpty(datasourceConfig)) {
                workOrderVo.setOrderDataBaseName(datasourceConfig.getName());
            }
            // 解析 operationType 名称
            if (workOrderVo.getOperationType() != null) {
                workOrderVo.setOperationTypeName(
                        WorkOrderOperationTypeEnum.getValue(workOrderVo.getOperationType()));
            }
            // 解析 orderParams JSON 到 fieldValues
            if (workOrderVo.getOrderParams() != null) {
                try {
                    List<WorkOrderFieldValueDTO> fieldValues = objectMapper.readValue(
                            workOrderVo.getOrderParams(),
                            objectMapper.getTypeFactory().constructCollectionType(List.class, WorkOrderFieldValueDTO.class));
                    workOrderVo.setFieldValues(fieldValues);
                } catch (JsonProcessingException e) {
                    log.warn("解析工单参数失败, 工单ID: {}", workOrderVo.getId(), e);
                }
            }
        });
        return workOrderVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<WorkOrder>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private Page<WorkOrderVO> convertWorkOrderVoPage(Page<WorkOrder> page) {
        return WorkOrderConvert.INSTANCE.convertWorkOrderVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param workOrderDto 工单DTO对象
     * @return List<WorkOrderVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public List<WorkOrderVO> list(WorkOrderDTO workOrderDto) {
        queryListCheck(workOrderDto);
        WorkOrder workOrder = convertWorkOrderListQuery(workOrderDto);
        QueryWrapper<WorkOrder> queryWrapper = new QueryWrapper<>(workOrder);
        buildListQueryWrapper(workOrder, queryWrapper);
        List<WorkOrder> workOrderList = workOrderRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<WorkOrderVO> workOrderVoList = convertWorkOrderVoList(workOrderList);
        return enhanceListResult(workOrderVoList);
    }

    /**
     * 集合条件检查
     *
     * @param workOrderDto 工单DTO对象
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void queryListCheck(WorkOrderDTO workOrderDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param workOrderDto 工单DTO对象
     * @return Page<WorkOrder>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private WorkOrder convertWorkOrderListQuery(WorkOrderDTO workOrderDto) {
        return WorkOrderConvert.INSTANCE.convertWorkOrder(workOrderDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param workOrder 工单
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildListQueryWrapper(WorkOrder workOrder, QueryWrapper<WorkOrder> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param workOrderList 工单列表
     * @return List<WorkOrderVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    public List<WorkOrderVO> convertWorkOrderVoList(List<WorkOrder> workOrderList) {
        return WorkOrderConvert.INSTANCE.convertWorkOrderVoList(workOrderList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param workOrderVoList 工单VO列表
     * @return List<WorkOrder>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private List<WorkOrderVO> enhanceListResult(List<WorkOrderVO> workOrderVoList) {
        workOrderVoList.forEach(workOrderVo -> {
        });
        return workOrderVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return WorkOrderVO
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public WorkOrderVO getById(Long id) {
        WorkOrder workOrder = workOrderRepository.getById(id);
        WorkOrderVO workOrderVo = convertWorkOrderVo(workOrder);
        return enhanceResult(workOrderVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param workOrder 工单
     * @return WorkOrderVO
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private WorkOrderVO convertWorkOrderVo(WorkOrder workOrder) {
        return WorkOrderConvert.INSTANCE.convertWorkOrderVo(workOrder);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param workOrderVo 工单VO
     * @return WorkOrder
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private WorkOrderVO enhanceResult(WorkOrderVO workOrderVo) {
        if (workOrderVo == null) {
            return null;
        }
        if (workOrderVo.getOperationType() != null) {
            workOrderVo.setOperationTypeName(
                    WorkOrderOperationTypeEnum.getValue(workOrderVo.getOperationType()));
        }
        if (workOrderVo.getOrderParams() != null) {
            try {
                List<WorkOrderFieldValueDTO> fieldValues = objectMapper.readValue(
                        workOrderVo.getOrderParams(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, WorkOrderFieldValueDTO.class));
                workOrderVo.setFieldValues(fieldValues);
            } catch (JsonProcessingException e) {
                log.warn("解析工单参数失败, 工单ID: {}", workOrderVo.getId(), e);
            }
        }
        return workOrderVo;
    }

    /**
     * 新增工单
     *
     * @param workOrderSaveDto 工单新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(WorkOrderSaveDTO workOrderSaveDto) {
        SqlBuildResult sqlBuildResult = saveCheck(workOrderSaveDto);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setOrderNo(IdUtil.objectId());
        workOrder.setOrderDataBase(workOrderSaveDto.getOrderDataBase());
        workOrder.setTemplateId(workOrderSaveDto.getTemplateId());
        workOrder.setOrderRemark(workOrderSaveDto.getOrderRemark());
        workOrder.setOrderSql(sqlBuildResult.mainSql);
        workOrder.setPreQuerySql(sqlBuildResult.preQuerySql);
        workOrder.setOrderStatus(0);
        workOrder.setStatus(true);
        // 获取模板信息设置 operationType 和 sqlMode
        WorkOrderTemplate template = workOrderTemplateRepository.getById(workOrderSaveDto.getTemplateId());
        workOrder.setOperationType(template.getOperationType());
        workOrder.setSqlMode(template.getSqlMode());
        // 序列化 fieldValues 为 JSON 存储
        try {
            workOrder.setOrderParams(objectMapper.writeValueAsString(workOrderSaveDto.getFieldValues()));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("工单参数序列化失败", e);
        }
        return workOrderRepository.save(workOrder);
    }

    /**
     * 保存检查：校验模板、字段、生成SQL
     * QUERY_DRIVEN 模式下会执行前置查询并将结果注入到主SQL中
     */
    private SqlBuildResult saveCheck(WorkOrderSaveDTO workOrderSaveDto) {
        // 1. 校验模板
        WorkOrderTemplate template = workOrderTemplateRepository.getById(workOrderSaveDto.getTemplateId());
        ArgumentAssert.notNull(template, "工单模板不存在");
        // 2. 查询模板所有字段定义
        List<WorkOrderTemplateField> fields = workOrderTemplateFieldRepository.list(
                new LambdaQueryWrapper<WorkOrderTemplateField>()
                        .eq(WorkOrderTemplateField::getTemplateId, workOrderSaveDto.getTemplateId())
                        .eq(WorkOrderTemplateField::getStatus, true));
        ArgumentAssert.notEmpty(fields, "工单模板字段为空");
        // 3. 校验参数
        paramValidator.validate(template, fields, workOrderSaveDto.getFieldValues());
        // 4. 生成SQL
        String mainSql = sqlBuilder.buildSql(template, fields, workOrderSaveDto.getFieldValues());
        // 5. 生成前置查询SQL（如果有）。A-05（2026-11-05）：保存只生成与落库，不再执行——
        // 前置查询（含目标库连接）统一推迟到 executePrepared（受 SQL_WORK_ORDER_EXECUTE step-up 保护）
        String preQuerySql = sqlBuilder.buildPreQuerySql(template, fields, workOrderSaveDto.getFieldValues());
        return new SqlBuildResult(mainSql, preQuerySql);
    }

    /**
     * 新增模型转换
     *
     * @param workOrderSaveDto 工单保存Dto
     * @return WorkOrder
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private WorkOrder convertWorkOrderSaveModel(WorkOrderSaveDTO workOrderSaveDto) {
        return WorkOrderConvert.INSTANCE.convertWorkOrder(workOrderSaveDto);
    }

    /**
     * 修改工单
     *
     * @param workOrderUpdateDto 工单修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(WorkOrderUpdateDTO workOrderUpdateDto) {
        SqlBuildResult sqlBuildResult = updateCheck(workOrderUpdateDto);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(workOrderUpdateDto.getId());
        workOrder.setOrderDataBase(workOrderUpdateDto.getOrderDataBase());
        workOrder.setTemplateId(workOrderUpdateDto.getTemplateId());
        workOrder.setOrderRemark(workOrderUpdateDto.getOrderRemark());
        workOrder.setOrderSql(sqlBuildResult.mainSql);
        workOrder.setPreQuerySql(sqlBuildResult.preQuerySql);
        workOrder.setOrderStatus(0);
        // 获取模板信息设置 operationType 和 sqlMode
        WorkOrderTemplate template = workOrderTemplateRepository.getById(workOrderUpdateDto.getTemplateId());
        workOrder.setOperationType(template.getOperationType());
        workOrder.setSqlMode(template.getSqlMode());
        // 序列化 fieldValues 为 JSON 存储
        try {
            workOrder.setOrderParams(objectMapper.writeValueAsString(workOrderUpdateDto.getFieldValues()));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("工单参数序列化失败", e);
        }
        LambdaUpdateWrapper<WorkOrder> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        lambdaUpdateWrapper.eq(WorkOrder::getId, workOrderUpdateDto.getId());
        return workOrderRepository.update(workOrder, lambdaUpdateWrapper);
    }

    /**
     * 更新检查：校验模板、字段、生成SQL
     * QUERY_DRIVEN 模式下会执行前置查询并将结果注入到主SQL中
     */
    private SqlBuildResult updateCheck(WorkOrderUpdateDTO workOrderUpdateDto) {
        // 1. 校验模板
        WorkOrderTemplate template = workOrderTemplateRepository.getById(workOrderUpdateDto.getTemplateId());
        ArgumentAssert.notNull(template, "工单模板不存在");
        // 2. 查询模板所有字段定义
        List<WorkOrderTemplateField> fields = workOrderTemplateFieldRepository.list(
                new LambdaQueryWrapper<WorkOrderTemplateField>()
                        .eq(WorkOrderTemplateField::getTemplateId, workOrderUpdateDto.getTemplateId())
                        .eq(WorkOrderTemplateField::getStatus, true));
        ArgumentAssert.notEmpty(fields, "工单模板字段为空");
        // 3. 校验参数
        paramValidator.validate(template, fields, workOrderUpdateDto.getFieldValues());
        // 4. 生成SQL
        String mainSql = sqlBuilder.buildSql(template, fields, workOrderUpdateDto.getFieldValues());
        // 5. 生成前置查询SQL（如果有）。A-05：与 save 一致，更新只生成与落库，
        // 前置查询统一推迟到 executePrepared（受 SQL_WORK_ORDER_EXECUTE step-up 保护）
        String preQuerySql = sqlBuilder.buildPreQuerySql(template, fields, workOrderUpdateDto.getFieldValues());
        return new SqlBuildResult(mainSql, preQuerySql);
    }

    /**
     * 构建修改条件
     *
     * @param workOrder 工单
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildUpdateWrapper(WorkOrder workOrder, LambdaUpdateWrapper<WorkOrder> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(WorkOrder::getId, workOrder.getId());
    }

    /**
     * 修改模型转换
     *
     * @param workOrderUpdateDto 工单更新对象
     * @return WorkOrder
     * @author zhouxinlei
     * @since 2025-04-10
     */
    public WorkOrder convertUpdateWorkOrderModel(WorkOrderUpdateDTO workOrderUpdateDto) {
        ArgumentAssert.notNull(workOrderUpdateDto.getId(), "ID不能为空");
        return WorkOrderConvert.INSTANCE.convertWorkOrder(workOrderUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return workOrderRepository.removeById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkOrderExecutionPreparation prepareExecution(Long id) {
        // 廉价校验（051 T3）：存在性 / 状态 / 数据源配置，全部发生在敏感操作证据消费之前。
        ArgumentAssert.notNull(id, "ID不能为空");
        WorkOrder workOrder = workOrderRepository.getById(id);
        ArgumentAssert.notNull(workOrder, "工单信息为空");
        Integer orderStatus = workOrder.getOrderStatus();
        ArgumentAssert.isFalse(orderStatus == 1, "工单状态为【执行成功】，不允许执行SQL");
        String orderDataBase = workOrder.getOrderDataBase();
        ArgumentAssert.notBlank(orderDataBase, "工单数据库编码不能为空");
        DatasourceConfig datasourceConfig = datasourceConfigRepository.getByCode(orderDataBase);
        ArgumentAssert.notNull(datasourceConfig, "数据源未配置");
        WorkOrderExecutionPreparation preparation = new WorkOrderExecutionPreparation();
        preparation.setWorkOrder(workOrder);
        preparation.setDatasourceConfig(datasourceConfig);
        return preparation;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean executePrepared(WorkOrderExecutionPreparation preparation,
                                   WorkOrderExecuteDTO executeDTO) {
        WorkOrder workOrder = preparation.getWorkOrder();
        DatasourceConfig datasourceConfig = preparation.getDatasourceConfig();
        Long id = workOrder.getId();
        String orderDataBase = workOrder.getOrderDataBase();
        // 4. 创建执行轨迹记录（状态=执行中）
        WorkOrderExecuteTrace trace = new WorkOrderExecuteTrace();
        trace.setWorkOrderId(workOrder.getId());
        trace.setWorkOrderNo(workOrder.getOrderNo());
        trace.setOrderDataBase(orderDataBase);
        trace.setOrderSql(workOrder.getOrderSql());
        trace.setExecutorName(executeDTO.getExecutorName());
        trace.setExecutorPhone(executeDTO.getExecutorPhone());
        trace.setExecuteStatus(0);
        workOrderExecuteTraceRepository.save(trace);
        // 5. 执行SQL并记录轨迹
        LambdaUpdateWrapper<WorkOrder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(WorkOrder::getId, id);
        long startTime = System.currentTimeMillis();
        try {
            DataSourceBundle bundle = dataSourceManagerFactory.getOrCreate(datasourceConfig);
            String executeSql = workOrder.getOrderSql();
            ArgumentAssert.notBlank(executeSql, "工单SQL不能为空");

            // 5.0 A-05（2026-11-05）：QUERY_DRIVEN 前置查询在执行期（step-up 之后）运行——
            // 校验只读 SELECT、超时与行数上限，再把结果注入主 SQL；前置查询无数据直接失败
            if (StrUtil.isNotBlank(workOrder.getPreQuerySql())) {
                PreQuerySqlValidator.validate(workOrder.getPreQuerySql());
                Map<String, String> preResults = executePreQuery(bundle, workOrder.getPreQuerySql());
                if (preResults == null || preResults.isEmpty()) {
                    throw new ArgumentException("前置查询未返回任何数据，请检查查询条件");
                }
                executeSql = injectPreQueryResults(executeSql, preResults);
            }

            // 5.1 使用 ScriptUtils 执行多语句SQL（整个SQL作为事务单元）
            final String finalSql = executeSql;
            bundle.getTransactionTemplate().execute(status -> {
                try {
                    Connection conn = DataSourceUtils.getConnection(bundle.getDataSource());
                    ScriptUtils.executeSqlScript(conn, new ByteArrayResource(finalSql.getBytes(StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    status.setRollbackOnly();
                    throw new RuntimeException(e);
                }
                return null;
            });
            long duration = System.currentTimeMillis() - startTime;
            // 更新轨迹：成功
            updateTraceStatus(trace.getId(), 1, duration, null);
            updateWrapper.set(WorkOrder::getOrderStatus, 1);
            workOrderRepository.update(updateWrapper);
            return true;
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            String errorMsg = e.getMessage();
            // 更新轨迹：失败
            updateTraceStatus(trace.getId(), 2, duration, errorMsg);
            updateWrapper.set(WorkOrder::getOrderStatus, 2);
            workOrderRepository.update(updateWrapper);
            log.error("执行SQL失败，工单ID: {}, SQL: {}", id, workOrder.getOrderSql(), e);
            throw new ArgumentException("数据库操作失败: " + errorMsg);
        }
    }

    private void updateTraceStatus(Long traceId, int status, long duration, String errorMessage) {
        LambdaUpdateWrapper<WorkOrderExecuteTrace> traceUpdateWrapper = new LambdaUpdateWrapper<>();
        traceUpdateWrapper.eq(WorkOrderExecuteTrace::getId, traceId)
                .set(WorkOrderExecuteTrace::getExecuteStatus, status)
                .set(WorkOrderExecuteTrace::getExecuteDuration, duration)
                .set(errorMessage != null, WorkOrderExecuteTrace::getErrorMessage, errorMessage);
        workOrderExecuteTraceRepository.update(traceUpdateWrapper);
    }

    /**
     * SQL构建结果，包含主执行SQL和前置查询SQL
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    private static class SqlBuildResult {
        private final String mainSql;
        private final String preQuerySql;

        SqlBuildResult(String mainSql, String preQuerySql) {
            this.mainSql = mainSql;
            this.preQuerySql = preQuerySql;
        }
    }

    /**
     * 执行前置查询，返回 {列名 → IN列表字符串} 的映射
     * 例如: {"project_code" → "('P001','P002')", "initiation_code" → "('I001')"}
     *
     * @param bundle      数据源捆绑包
     * @param preQuerySql 解析后的前置查询SQL
     * @return 列名到IN列表字符串的映射
     */
    private Map<String, String> executePreQuery(DataSourceBundle bundle, String preQuerySql) {
        PreQuerySqlValidator.validate(preQuerySql);
        // A-05：前置查询以只读事务 + 语句超时 + 行数上限运行，防 DoS 与越权写；
        // 超时/行数设置只作用于本查询（bundle 的 JdbcTemplate 不承载其他查询路径）
        org.springframework.transaction.support.TransactionTemplate readOnlyTemplate =
                new org.springframework.transaction.support.TransactionTemplate(bundle.getTransactionManager());
        readOnlyTemplate.setReadOnly(true);
        Map<String, String> queryResult = readOnlyTemplate.execute(status -> {
            JdbcTemplate jdbcTemplate = bundle.getJdbcTemplate();
            jdbcTemplate.setQueryTimeout(5);
            jdbcTemplate.setMaxRows(100);
            return jdbcTemplate.query(preQuerySql, rs -> {
            Map<String, List<String>> columnValues = new LinkedHashMap<>();
            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            while (rs.next()) {
                for (int i = 1; i <= colCount; i++) {
                    String colName = meta.getColumnLabel(i);
                    String value = rs.getString(i);
                    if (value != null) {
                        columnValues.computeIfAbsent(colName, k -> new ArrayList<>())
                                .add(quoteSqlString(value));
                    }
                }
            }
            // 前置查询无数据时返回空Map，由调用方判断处理
            if (columnValues.isEmpty()) {
                return new LinkedHashMap<>();
            }
            // 转为 IN 列表字符串
            Map<String, String> result = new LinkedHashMap<>();
            columnValues.forEach((col, vals) ->
                    result.put(col, "(" + String.join(",", vals) + ")"));
            return result;
            });
        });
        return queryResult == null ? new LinkedHashMap<>() : queryResult;
    }

    /**
     * 替换主SQL中的 {{pre.columnName}} 占位符为前置查询结果
     *
     * @param sql        主执行SQL（含 {{pre.*}} 占位符）
     * @param preResults 前置查询结果 {列名 → IN列表字符串}
     * @return 替换后的完整SQL
     */
    private String injectPreQueryResults(String sql, Map<String, String> preResults) {
        for (Map.Entry<String, String> entry : preResults.entrySet()) {
            String placeholder = "{{pre." + entry.getKey() + "}}";
            String value = entry.getValue();
            // 检测占位符前面是否紧挨着 ( ，如果是则去掉结果的外层括号，避免双重括号
            int idx = sql.indexOf(placeholder);
            if (idx > 0 && sql.charAt(idx - 1) == '(') {
                if (value.startsWith("(") && value.endsWith(")")) {
                    value = value.substring(1, value.length() - 1);
                }
            }
            sql = sql.replace(placeholder, value);
        }
        // 检查是否有未替换的 {{pre.*}} 占位符
        Matcher matcher = Pattern.compile("\\{\\{pre\\.(\\w+)}}").matcher(sql);
        if (matcher.find()) {
            throw new ArgumentException("前置查询结果缺少列: " + matcher.group(1));
        }
        return sql;
    }

    /**
     * SQL字符串值加引号并转义，用于构建IN列表
     * 例如: PROJ001 → 'PROJ001'
     */
    private String quoteSqlString(String value) {
        String escaped = value.replace("'", "''");
        return "'" + escaped + "'";
    }

}
