package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.convert.WorkOrderTemplateFieldConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.WorkOrderTemplateFieldService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 工单模板 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkOrderTemplateFieldServiceImpl implements WorkOrderTemplateFieldService {

    private final WorkOrderTemplateFieldRepository workOrderTemplateFieldRepository;

    /**
     * 分页条件查询
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @param page 分页入参
     * @return Page<WorkOrderTemplateFieldVO>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    @Override
    public Page<WorkOrderTemplateFieldVO> page(Page<WorkOrderTemplateField> page, WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        queryPageCheck(workOrderTemplateFieldDto);
        WorkOrderTemplateField workOrderTemplateField = convertPageQueryWorkOrderTemplateField(workOrderTemplateFieldDto);
        QueryWrapper<WorkOrderTemplateField> queryWrapper = new QueryWrapper<>(workOrderTemplateField);
        buildPageQueryWrapper(workOrderTemplateField, queryWrapper);
        Page<WorkOrderTemplateField> workOrderTemplateFieldPage = workOrderTemplateFieldRepository.page(page, queryWrapper);
        return enhancePageResult(convertWorkOrderTemplateFieldVoPage(workOrderTemplateFieldPage));
    }

    /**
     * 分页条件检查
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void queryPageCheck(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @return WorkOrderTemplateField
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private WorkOrderTemplateField convertPageQueryWorkOrderTemplateField(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateField(workOrderTemplateFieldDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param workOrderTemplateField 工单模板
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void buildPageQueryWrapper(WorkOrderTemplateField workOrderTemplateField, QueryWrapper<WorkOrderTemplateField> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param workOrderTemplateFieldVoPage 分页显示VO
     * @return Page<WorkOrderTemplateField>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private Page<WorkOrderTemplateFieldVO> enhancePageResult(Page<WorkOrderTemplateFieldVO> workOrderTemplateFieldVoPage) {
        workOrderTemplateFieldVoPage.getRecords().forEach(workOrderTemplateFieldVO -> {
        });
        return workOrderTemplateFieldVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<WorkOrderTemplateField>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private Page<WorkOrderTemplateFieldVO> convertWorkOrderTemplateFieldVoPage(Page<WorkOrderTemplateField> page) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateFieldVoPage(page);
    }


    /**
     * 分页条件检查
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @return List<WorkOrderTemplateFieldVO>
     * @author zhouxinlei
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     * @since 2026-01-10 14:48:20
     */
    @Override
    public List<WorkOrderTemplateFieldVO> list(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        queryListCheck(workOrderTemplateFieldDto);
        WorkOrderTemplateField workOrderTemplateField = convertWorkOrderTemplateFieldListQuery(workOrderTemplateFieldDto);
        QueryWrapper<WorkOrderTemplateField> queryWrapper = new QueryWrapper<>(workOrderTemplateField);
        buildListQueryWrapper(workOrderTemplateField, queryWrapper);
        List<WorkOrderTemplateField> workOrderTemplateFieldList = workOrderTemplateFieldRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<WorkOrderTemplateFieldVO> workOrderTemplateFieldVoList = convertWorkOrderTemplateFieldVoList(workOrderTemplateFieldList);
        return enhanceListResult(workOrderTemplateFieldVoList);
    }

    /**
     * 集合条件检查
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void queryListCheck(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        ArgumentAssert.notNull(workOrderTemplateFieldDto.getTemplateId(), "工单模板Id不能为空");
    }

    /**
     * 列表查询模型转换
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @return Page<WorkOrderTemplateField>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private WorkOrderTemplateField convertWorkOrderTemplateFieldListQuery(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateField(workOrderTemplateFieldDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param workOrderTemplateField 工单模板
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void buildListQueryWrapper(WorkOrderTemplateField workOrderTemplateField, QueryWrapper<WorkOrderTemplateField> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param workOrderTemplateFieldList 工单模板列表
     * @return List<WorkOrderTemplateFieldVO>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    public List<WorkOrderTemplateFieldVO> convertWorkOrderTemplateFieldVoList(List<WorkOrderTemplateField> workOrderTemplateFieldList) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateFieldVoList(workOrderTemplateFieldList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param workOrderTemplateFieldVoList 工单模板VO列表
     * @return List<WorkOrderTemplateField>
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private List<WorkOrderTemplateFieldVO> enhanceListResult(List<WorkOrderTemplateFieldVO> workOrderTemplateFieldVoList) {
        workOrderTemplateFieldVoList.forEach(workOrderTemplateFieldVO -> {
        });
        return workOrderTemplateFieldVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return WorkOrderTemplateFieldVO
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    @Override
    public WorkOrderTemplateFieldVO getById(Long id) {
        WorkOrderTemplateField workOrderTemplateField = workOrderTemplateFieldRepository.getById(id);
        WorkOrderTemplateFieldVO workOrderTemplateFieldVo = convertWorkOrderTemplateFieldVo(workOrderTemplateField);
        return enhanceResult(workOrderTemplateFieldVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param workOrderTemplateField 工单模板
     * @return WorkOrderTemplateFieldVO
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private WorkOrderTemplateFieldVO convertWorkOrderTemplateFieldVo(WorkOrderTemplateField workOrderTemplateField) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateFieldVo(workOrderTemplateField);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param workOrderTemplateFieldVO 工单模板VO
     * @return WorkOrderTemplateField
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private WorkOrderTemplateFieldVO enhanceResult(WorkOrderTemplateFieldVO workOrderTemplateFieldVO) {
        return workOrderTemplateFieldVO;
    }

    /**
     * 新增工单模板
     *
     * @param workOrderTemplateFieldSaveDto 工单模板新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto) {
        saveCheck(workOrderTemplateFieldSaveDto);
        WorkOrderTemplateField workOrderTemplateField = convertWorkOrderTemplateFieldSaveModel(workOrderTemplateFieldSaveDto);
        return workOrderTemplateFieldRepository.save(workOrderTemplateField);
    }

    /**
     * 保存检查
     *
     * @param workOrderTemplateFieldSaveDto 工单模板保存Dto
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void saveCheck(WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto) {
        ArgumentAssert.notNull(workOrderTemplateFieldSaveDto.getTemplateId(), "工单模板Id不能为空");
        ArgumentAssert.notEmpty(workOrderTemplateFieldSaveDto.getFieldCode(), "工单模板字段不能为空");
        ArgumentAssert.notEmpty(workOrderTemplateFieldSaveDto.getFieldName(), "工单模板字段名称不能为空");
    }

    /**
     * 新增模型转换
     *
     * @param workOrderTemplateFieldSaveDto 工单模板保存Dto
     * @return WorkOrderTemplateField
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private WorkOrderTemplateField convertWorkOrderTemplateFieldSaveModel(WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto) {
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateField(workOrderTemplateFieldSaveDto);
    }

    /**
     * 修改工单模板
     *
     * @param workOrderTemplateFieldUpdateDto 工单模板修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto) {
        updateCheck(workOrderTemplateFieldUpdateDto);
        WorkOrderTemplateField workOrderTemplateField = convertUpdateWorkOrderTemplateFieldModel(workOrderTemplateFieldUpdateDto);
        LambdaUpdateWrapper<WorkOrderTemplateField> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(workOrderTemplateField, lambdaUpdateWrapper);
        return workOrderTemplateFieldRepository.update(workOrderTemplateField, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param workOrderTemplateFieldUpdateDto 工单模板更新对象
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void updateCheck(WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto) {
        ArgumentAssert.notNull(workOrderTemplateFieldUpdateDto.getId(), "工单模板字段Id不能为空");
        ArgumentAssert.notNull(workOrderTemplateFieldUpdateDto.getTemplateId(), "工单模板Id不能为空");
        ArgumentAssert.notEmpty(workOrderTemplateFieldUpdateDto.getFieldCode(), "工单模板字段不能为空");
        ArgumentAssert.notEmpty(workOrderTemplateFieldUpdateDto.getFieldName(), "工单模板字段名称不能为空");
    }

    /**
     * 构建修改条件
     *
     * @param workOrderTemplateField 工单模板
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    private void buildUpdateWrapper(WorkOrderTemplateField workOrderTemplateField, LambdaUpdateWrapper<WorkOrderTemplateField> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(WorkOrderTemplateField::getId, workOrderTemplateField.getId());
    }

    /**
     * 修改模型转换
     *
     * @param workOrderTemplateFieldUpdateDto 工单模板更新对象
     * @return WorkOrderTemplateField
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    public WorkOrderTemplateField convertUpdateWorkOrderTemplateFieldModel(WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto) {
        ArgumentAssert.notNull(workOrderTemplateFieldUpdateDto.getId(), "ID不能为空");
        return WorkOrderTemplateFieldConvert.INSTANCE.convertWorkOrderTemplateField(workOrderTemplateFieldUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-10 14:48:20
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return workOrderTemplateFieldRepository.removeById(id);
    }

}
