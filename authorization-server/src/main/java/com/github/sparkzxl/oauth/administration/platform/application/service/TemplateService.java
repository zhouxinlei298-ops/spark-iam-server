package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;

/**
 * <p>
 * 模板配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
public interface TemplateService {


    /**
     * 模板配置分页条件查询
     *
     * @param page         分页入参
     * @param templateDto 模板配置DTO分页查询对象
     * @return Page<TemplateVO>
     */
    Page<TemplateVO> page(Page<Template> page, TemplateDTO templateDto);


    /**
     * 模板配置集合条件查询
     *
     * @param templateDto 模板配置DTO查询对象
     * @return List<TemplateVO>
     */
    List<TemplateVO> list(TemplateDTO templateDto);


    /**
     * 根据id查询模板配置
     *
     * @param id id
     * @return TemplateVO
     */
    TemplateVO getById(Long id);

    /**
     * 新增模板配置
     *
     * @param templateSaveDto 模板配置新增DTO
     * @return boolean
     */
    boolean save(TemplateSaveDTO templateSaveDto);


    /**
     * 修改模板配置
     *
     * @param templateUpdateDto 模板配置修改DTO
     * @return boolean
     */
    boolean updateById(TemplateUpdateDTO templateUpdateDto);


    /**
     * 根据id删除模板配置
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
