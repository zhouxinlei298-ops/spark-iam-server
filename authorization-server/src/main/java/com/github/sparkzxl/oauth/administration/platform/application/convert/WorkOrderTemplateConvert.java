package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 工单模板 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-05-29
 */
@Mapper
public interface WorkOrderTemplateConvert {

    WorkOrderTemplateConvert INSTANCE = Mappers.getMapper(WorkOrderTemplateConvert.class);

    /**
     * workOrderTemplateDto转换为WorkOrderTemplate
     *
     * @param workOrderTemplateDto 工单模板DTO对象
     * @return WorkOrderTemplate
     */
    WorkOrderTemplate convertWorkOrderTemplate(WorkOrderTemplateDTO workOrderTemplateDto);

    /**
     * workOrderTemplateSaveDto转换为WorkOrderTemplate
     *
     * @param workOrderTemplateSaveDto 工单模板保存对象
     * @return WorkOrderTemplate
     */
    WorkOrderTemplate convertWorkOrderTemplate(WorkOrderTemplateSaveDTO workOrderTemplateSaveDto);

    /**
     * workOrderTemplateUpdateDto转换为WorkOrderTemplate
     *
     * @param workOrderTemplateUpdateDto 工单模板更新对象
     * @return WorkOrderTemplate
     */
    WorkOrderTemplate convertWorkOrderTemplate(WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto);

    /**
     * WorkOrderTemplate转换为WorkOrderTemplateVO
     *
     * @param workOrderTemplate 工单模板DTO对象
     * @return WorkOrderTemplateVO
     */
    WorkOrderTemplateVO convertWorkOrderTemplateVo(WorkOrderTemplate workOrderTemplate);

    /**
     * workOrderTemplate列表转换为WorkOrderTemplateVO列表
     *
     * @param workOrderTemplateList 工单模板列表
     * @return List<WorkOrderTemplateVO>
     */
    List<WorkOrderTemplateVO> convertWorkOrderTemplateVoList(List<WorkOrderTemplate> workOrderTemplateList);

    /**
     * 工单模板分页对象转换为WorkOrderTemplateVO分页对象
     *
     * @param workOrderTemplatePage 工单模板分页对象
     * @return Page<WorkOrderTemplateVO>
     */
    Page<WorkOrderTemplateVO> convertWorkOrderTemplateVoPage(Page<WorkOrderTemplate> workOrderTemplatePage);
}
