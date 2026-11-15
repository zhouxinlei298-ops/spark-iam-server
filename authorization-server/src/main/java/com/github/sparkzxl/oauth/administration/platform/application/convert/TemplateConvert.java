package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 模板配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Mapper
public interface TemplateConvert {

    TemplateConvert INSTANCE = Mappers.getMapper(TemplateConvert.class);

    /**
     * templateDto转换为Template
     *
     * @param templateDto 模板配置DTO对象
     * @return Template
     */
    Template convertTemplate(TemplateDTO templateDto);

    /**
     * templateSaveDto转换为Template
     *
     * @param templateSaveDto 模板配置保存对象
     * @return Template
     */
    Template convertTemplate(TemplateSaveDTO templateSaveDto);

    /**
     * templateUpdateDto转换为Template
     *
     * @param templateUpdateDto 模板配置更新对象
     * @return Template
     */
    Template convertTemplate(TemplateUpdateDTO templateUpdateDto);

    /**
     * Template转换为TemplateVO
     *
     * @param template 模板配置DTO对象
     * @return TemplateVO
     */
    TemplateVO convertTemplateVo(Template template);

    /**
     * template列表转换为TemplateVO列表
     *
     * @param templateList 模板配置列表
     * @return List<TemplateVO>
     */
    List<TemplateVO> convertTemplateVoList(List<Template> templateList);

    /**
     * 模板配置分页对象转换为TemplateVO分页对象
     *
     * @param templatePage 模板配置分页对象
     * @return Page<TemplateVO>
     */
    Page<TemplateVO> convertTemplateVoPage(Page<Template> templatePage);
}
