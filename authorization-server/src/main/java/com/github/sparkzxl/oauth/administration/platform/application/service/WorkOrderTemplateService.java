package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderTemplateVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 工单模板 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-05-29
 */
public interface WorkOrderTemplateService {


    /**
     * 工单模板分页条件查询
     *
     * @param page                  分页入参
     * @param workOrderTemplateDto 工单模板DTO分页查询对象
     * @return Page<WorkOrderTemplateVO>
     */
    Page<WorkOrderTemplateVO> page(Page<WorkOrderTemplate> page, WorkOrderTemplateDTO workOrderTemplateDto);


    /**
     * 工单模板集合条件查询
     *
     * @param workOrderTemplateDto 工单模板DTO查询对象
     * @return List<WorkOrderTemplateVO>
     */
    List<WorkOrderTemplateVO> list(WorkOrderTemplateDTO workOrderTemplateDto);


    /**
     * 根据id查询工单模板
     *
     * @param id id
     * @return WorkOrderTemplateVO
     */
    WorkOrderTemplateVO getById(Long id);

    /**
     * 新增工单模板
     *
     * @param workOrderTemplateSaveDto 工单模板新增DTO
     * @return boolean
     */
    boolean save(WorkOrderTemplateSaveDTO workOrderTemplateSaveDto);


    /**
     * 修改工单模板
     *
     * @param workOrderTemplateUpdateDto 工单模板修改DTO
     * @return boolean
     */
    boolean updateById(WorkOrderTemplateUpdateDTO workOrderTemplateUpdateDto);


    /**
     * 根据id删除工单模板
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);


    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    Integer importExcel(MultipartFile multipartFile);


    /**
     * Excel导出
     *
     * @param workOrderTemplateDto 工单模板导出DTO
     * @param response             http response
     */
    void exportData(WorkOrderTemplateDTO workOrderTemplateDto, HttpServletResponse response);
}
