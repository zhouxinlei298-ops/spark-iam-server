package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 工单模板 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Mapper
public interface WorkOrderTemplateFieldConvert {

    WorkOrderTemplateFieldConvert INSTANCE = Mappers.getMapper(WorkOrderTemplateFieldConvert.class);

    /**
     * workOrderTemplateFieldDto转换为WorkOrderTemplateField
     *
     * @param workOrderTemplateFieldDto 工单模板DTO对象
     * @return WorkOrderTemplateField
     */
    WorkOrderTemplateField convertWorkOrderTemplateField(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto);

    /**
     * workOrderTemplateFieldSaveDto转换为WorkOrderTemplateField
     *
     * @param workOrderTemplateFieldSaveDto 工单模板保存对象
     * @return WorkOrderTemplateField
     */
    WorkOrderTemplateField convertWorkOrderTemplateField(WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto);

    /**
     * workOrderTemplateFieldUpdateDto转换为WorkOrderTemplateField
     *
     * @param workOrderTemplateFieldUpdateDto 工单模板更新对象
     * @return WorkOrderTemplateField
     */
    WorkOrderTemplateField convertWorkOrderTemplateField(WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto);

    /**
     * WorkOrderTemplateField转换为WorkOrderTemplateFieldVO
     *
     * @param workOrderTemplateField 工单模板DTO对象
     * @return WorkOrderTemplateFieldVO
     */
    WorkOrderTemplateFieldVO convertWorkOrderTemplateFieldVo(WorkOrderTemplateField workOrderTemplateField);

    /**
     * workOrderTemplateField列表转换为WorkOrderTemplateFieldVO列表
     *
     * @param workOrderTemplateFieldList 工单模板列表
     * @return List<WorkOrderTemplateFieldVO>
     */
    List<WorkOrderTemplateFieldVO> convertWorkOrderTemplateFieldVoList(List<WorkOrderTemplateField> workOrderTemplateFieldList);

    /**
     * 工单模板分页对象转换为WorkOrderTemplateFieldVO分页对象
     *
     * @param workOrderTemplateFieldPage 工单模板分页对象
     * @return Page<WorkOrderTemplateFieldVO>
     */
    Page<WorkOrderTemplateFieldVO> convertWorkOrderTemplateFieldVoPage(Page<WorkOrderTemplateField> workOrderTemplateFieldPage);
}
