package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.WorkOrderTemplateConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderTemplateService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderOperationTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderSqlModeEnum;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 工单模板 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-05-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderTemplateServiceImpl implements WorkOrderTemplateService {

    private final WorkOrderTemplateRepository workOrderTemplateRepository;

    /**
     * 分页条件查询
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @param page 分页入参
     * @return Page<WorkOrderTemplateVO>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    public Page<WorkOrderTemplateVO> page(Page<WorkOrderTemplate> page, WorkOrderTemplateDTO workOrderTemplateDto) {
        queryPageCheck(workOrderTemplateDto);
        WorkOrderTemplate workOrderTemplate = convertPageQueryWorkOrderTemplate(workOrderTemplateDto);
        QueryWrapper<WorkOrderTemplate> queryWrapper = new QueryWrapper<>(workOrderTemplate);
        buildPageQueryWrapper(workOrderTemplate, queryWrapper);
        Page<WorkOrderTemplate> workOrderTemplatePage = workOrderTemplateRepository.page(page, queryWrapper);
        return enhancePageResult(convertWorkOrderTemplateVoPage(workOrderTemplatePage));
    }

    /**
     * 分页条件检查
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void queryPageCheck(WorkOrderTemplateDTO workOrderTemplateDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @return WorkOrderTemplate
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private WorkOrderTemplate convertPageQueryWorkOrderTemplate(WorkOrderTemplateDTO workOrderTemplateDto) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplate(workOrderTemplateDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param workOrderTemplate 工单模板
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void buildPageQueryWrapper(WorkOrderTemplate workOrderTemplate, QueryWrapper<WorkOrderTemplate> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param workOrderTemplateVoPage 分页显示VO
     * @return Page<WorkOrderTemplate>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private Page<WorkOrderTemplateVO> enhancePageResult(Page<WorkOrderTemplateVO> workOrderTemplateVoPage) {
        workOrderTemplateVoPage.getRecords().forEach(workOrderTemplateVO -> {
            workOrderTemplateVO.setOperationTypeName(
                    WorkOrderOperationTypeEnum.getValue(workOrderTemplateVO.getOperationType()));
            workOrderTemplateVO.setSqlModeName(
                    WorkOrderSqlModeEnum.getValue(workOrderTemplateVO.getSqlMode()));
        });
        return workOrderTemplateVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<WorkOrderTemplate>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private Page<WorkOrderTemplateVO> convertWorkOrderTemplateVoPage(Page<WorkOrderTemplate> page) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplateVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @return List<WorkOrderTemplateVO>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    public List<WorkOrderTemplateVO> list(WorkOrderTemplateDTO workOrderTemplateDto) {
        queryListCheck(workOrderTemplateDto);
        WorkOrderTemplate workOrderTemplate = convertWorkOrderTemplateListQuery(workOrderTemplateDto);
        QueryWrapper<WorkOrderTemplate> queryWrapper = new QueryWrapper<>(workOrderTemplate);
        buildListQueryWrapper(workOrderTemplate, queryWrapper);
        List<WorkOrderTemplate> workOrderTemplateList = workOrderTemplateRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<WorkOrderTemplateVO> workOrderTemplateVoList = convertWorkOrderTemplateVoList(workOrderTemplateList);
        return enhanceListResult(workOrderTemplateVoList);
    }

    /**
     * 集合条件检查
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void queryListCheck(WorkOrderTemplateDTO workOrderTemplateDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @return Page<WorkOrderTemplate>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private WorkOrderTemplate convertWorkOrderTemplateListQuery(WorkOrderTemplateDTO workOrderTemplateDto) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplate(workOrderTemplateDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param workOrderTemplate 工单模板
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void buildListQueryWrapper(WorkOrderTemplate workOrderTemplate, QueryWrapper<WorkOrderTemplate> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param workOrderTemplateList 工单模板列表
     * @return List<WorkOrderTemplateVO>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    public List<WorkOrderTemplateVO> convertWorkOrderTemplateVoList(List<WorkOrderTemplate> workOrderTemplateList) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplateVoList(workOrderTemplateList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param workOrderTemplateVoList 工单模板VO列表
     * @return List<WorkOrderTemplate>
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private List<WorkOrderTemplateVO> enhanceListResult(List<WorkOrderTemplateVO> workOrderTemplateVoList) {
        workOrderTemplateVoList.forEach(workOrderTemplateVO -> {
            workOrderTemplateVO.setOperationTypeName(
                    WorkOrderOperationTypeEnum.getValue(workOrderTemplateVO.getOperationType()));
        });
        return workOrderTemplateVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return WorkOrderTemplateVO
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    public WorkOrderTemplateVO getById(Long id) {
        WorkOrderTemplate workOrderTemplate = workOrderTemplateRepository.getById(id);
        WorkOrderTemplateVO workOrderTemplateVo = convertWorkOrderTemplateVo(workOrderTemplate);
        return enhanceResult(workOrderTemplateVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param workOrderTemplate 工单模板
     * @return WorkOrderTemplateVO
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private WorkOrderTemplateVO convertWorkOrderTemplateVo(WorkOrderTemplate workOrderTemplate) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplateVo(workOrderTemplate);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param workOrderTemplateVO 工单模板VO
     * @return WorkOrderTemplate
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private WorkOrderTemplateVO enhanceResult(WorkOrderTemplateVO workOrderTemplateVO) {
        if (ObjectUtils.isEmpty(workOrderTemplateVO)) {
            return workOrderTemplateVO;
        }
        workOrderTemplateVO.setOperationTypeName(
                WorkOrderOperationTypeEnum.getValue(workOrderTemplateVO.getOperationType()));
        return workOrderTemplateVO;
    }

    /**
     * 新增工单模板
     *
     * @param workOrderTemplateSaveDto 工单模板新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(WorkOrderTemplateSaveDTO workOrderTemplateSaveDto) {
        saveCheck(workOrderTemplateSaveDto);
        WorkOrderTemplate workOrderTemplate = convertWorkOrderTemplateSaveModel(workOrderTemplateSaveDto);
        return workOrderTemplateRepository.save(workOrderTemplate);
    }

    /**
     * 保存检查
     *
     * @param workOrderTemplateSaveDto 工单模板保存Dto
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void saveCheck(WorkOrderTemplateSaveDTO workOrderTemplateSaveDto) {
        if (WorkOrderSqlModeEnum.QUERY_DRIVEN.getCode().equals(workOrderTemplateSaveDto.getSqlMode())) {
            validateQueryDrivenTemplate(workOrderTemplateSaveDto.getContent(), workOrderTemplateSaveDto.getPreQuerySql());
        }
    }

    /**
     * 新增模型转换
     *
     * @param workOrderTemplateSaveDto 工单模板保存Dto
     * @return WorkOrderTemplate
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private WorkOrderTemplate convertWorkOrderTemplateSaveModel(WorkOrderTemplateSaveDTO workOrderTemplateSaveDto) {
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplate(workOrderTemplateSaveDto);
    }

    /**
     * 修改工单模板
     *
     * @param workOrderTemplateUpdateDto 工单模板修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto) {
        updateCheck(workOrderTemplateUpdateDto);
        WorkOrderTemplate workOrderTemplate = convertUpdateWorkOrderTemplateModel(workOrderTemplateUpdateDto);
        LambdaUpdateWrapper<WorkOrderTemplate> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(workOrderTemplate, lambdaUpdateWrapper);
        return workOrderTemplateRepository.update(workOrderTemplate, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param workOrderTemplateUpdateDto 工单模板更新对象
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void updateCheck(WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto) {
        ArgumentAssert.notNull(workOrderTemplateUpdateDto.getId(), "ID不能为空");
        if (WorkOrderSqlModeEnum.QUERY_DRIVEN.getCode().equals(workOrderTemplateUpdateDto.getSqlMode())) {
            validateQueryDrivenTemplate(workOrderTemplateUpdateDto.getContent(), workOrderTemplateUpdateDto.getPreQuerySql());
        }
    }

    /**
     * QUERY_DRIVEN 模板配置校验
     */
    private void validateQueryDrivenTemplate(String content, String preQuerySql) {
        ArgumentAssert.notBlank(preQuerySql, "QUERY_DRIVEN模式必须配置前置查询SQL");
        ArgumentAssert.notBlank(content, "QUERY_DRIVEN模式必须配置主执行SQL模板");
        if (!content.contains("{{pre.")) {
            throw new ArgumentException("QUERY_DRIVEN模式的主执行SQL必须包含 {{pre.columnName}} 占位符");
        }
    }

    /**
     * 构建修改条件
     *
     * @param workOrderTemplate 工单模板
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2025-05-29
     */
    private void buildUpdateWrapper(WorkOrderTemplate workOrderTemplate, LambdaUpdateWrapper<WorkOrderTemplate> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(WorkOrderTemplate::getId, workOrderTemplate.getId());
    }

    /**
     * 修改模型转换
     *
     * @param workOrderTemplateUpdateDto 工单模板更新对象
     * @return WorkOrderTemplate
     * @author zhouxinlei
     * @since 2025-05-29
     */
    public WorkOrderTemplate convertUpdateWorkOrderTemplateModel(WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto) {
        ArgumentAssert.notNull(workOrderTemplateUpdateDto.getId(), "ID不能为空");
        return WorkOrderTemplateConvert.INSTANCE.convertWorkOrderTemplate(workOrderTemplateUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return workOrderTemplateRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param workOrderTemplateDto 工单模板导出DTO
     * @param response             http response
     * @author zhouxinlei
     * @since 2025-05-29
     */
    @Override
    public void exportData(WorkOrderTemplateDTO workOrderTemplateDto, HttpServletResponse response) {

    }
}
