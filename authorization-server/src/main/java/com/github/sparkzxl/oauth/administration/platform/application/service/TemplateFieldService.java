package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;

/**
 * <p>
 * 模板配置字段 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
public interface TemplateFieldService {


    /**
     * 模板配置字段分页条件查询
     *
     * @param page              分页入参
     * @param templateFieldDto 模板配置字段DTO分页查询对象
     * @return Page<TemplateFieldVO>
     */
    Page<TemplateFieldVO> page(Page<TemplateField> page, TemplateFieldDTO templateFieldDto);


    /**
     * 模板配置字段集合条件查询
     *
     * @param templateFieldDto 模板配置字段DTO查询对象
     * @return List<TemplateFieldVO>
     */
    List<TemplateFieldVO> list(TemplateFieldDTO templateFieldDto);


    /**
     * 根据id查询模板配置字段
     *
     * @param id id
     * @return TemplateFieldVO
     */
    TemplateFieldVO getById(Long id);

    /**
     * 新增模板配置字段
     *
     * @param templateFieldSaveDto 模板配置字段新增DTO
     * @return boolean
     */
    boolean save(TemplateFieldSaveDTO templateFieldSaveDto);


    /**
     * 修改模板配置字段
     *
     * @param templateFieldUpdateDto 模板配置字段修改DTO
     * @return boolean
     */
    boolean updateById(TemplateFieldUpdateDTO templateFieldUpdateDto);


    /**
     * 根据id删除模板配置字段
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
