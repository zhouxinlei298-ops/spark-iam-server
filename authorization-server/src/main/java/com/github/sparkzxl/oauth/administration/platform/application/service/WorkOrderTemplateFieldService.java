package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;

/**
 * <p>
 * 工单模板 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
public interface WorkOrderTemplateFieldService {


    /**
     * 工单模板分页条件查询
     *
     * @param page                       分页入参
     * @param workOrderTemplateFieldDto 工单模板DTO分页查询对象
     * @return Page<WorkOrderTemplateFieldVO>
     */
    Page<WorkOrderTemplateFieldVO> page(Page<WorkOrderTemplateField> page, WorkOrderTemplateFieldDTO workOrderTemplateFieldDto);


    /**
     * 工单模板集合条件查询
     *
     * @param workOrderTemplateFieldDto 工单模板DTO查询对象
     * @return List<WorkOrderTemplateFieldVO>
     */
    List<WorkOrderTemplateFieldVO> list(WorkOrderTemplateFieldDTO workOrderTemplateFieldDto);


    /**
     * 根据id查询工单模板
     *
     * @param id id
     * @return WorkOrderTemplateFieldVO
     */
    WorkOrderTemplateFieldVO getById(Long id);

    /**
     * 新增工单模板
     *
     * @param workOrderTemplateFieldSaveDto 工单模板新增DTO
     * @return boolean
     */
    boolean save(WorkOrderTemplateFieldSaveDTO workOrderTemplateFieldSaveDto);


    /**
     * 修改工单模板
     *
     * @param workOrderTemplateFieldUpdateDto 工单模板修改DTO
     * @return boolean
     */
    boolean updateById(WorkOrderTemplateFieldUpdateDTO workOrderTemplateFieldUpdateDto);


    /**
     * 根据id删除工单模板
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
