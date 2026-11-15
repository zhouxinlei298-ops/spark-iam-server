package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 模板配置字段 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Mapper
public interface TemplateFieldConvert {

    TemplateFieldConvert INSTANCE = Mappers.getMapper(TemplateFieldConvert.class);

    /**
     * templateFieldDto转换为TemplateField
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @return TemplateField
     */
    TemplateField convertTemplateField(TemplateFieldDTO templateFieldDto);

    /**
     * templateFieldSaveDto转换为TemplateField
     *
     * @param templateFieldSaveDto 模板配置字段保存对象
     * @return TemplateField
     */
    TemplateField convertTemplateField(TemplateFieldSaveDTO templateFieldSaveDto);

    /**
     * templateFieldUpdateDto转换为TemplateField
     *
     * @param templateFieldUpdateDto 模板配置字段更新对象
     * @return TemplateField
     */
    TemplateField convertTemplateField(TemplateFieldUpdateDTO templateFieldUpdateDto);

    /**
     * TemplateField转换为TemplateFieldVO
     *
     * @param templateField 模板配置字段DTO对象
     * @return TemplateFieldVO
     */
    TemplateFieldVO convertTemplateFieldVo(TemplateField templateField);

    /**
     * templateField列表转换为TemplateFieldVO列表
     *
     * @param templateFieldList 模板配置字段列表
     * @return List<TemplateFieldVO>
     */
    List<TemplateFieldVO> convertTemplateFieldVoList(List<TemplateField> templateFieldList);

    /**
     * 模板配置字段分页对象转换为TemplateFieldVO分页对象
     *
     * @param templateFieldPage 模板配置字段分页对象
     * @return Page<TemplateFieldVO>
     */
    Page<TemplateFieldVO> convertTemplateFieldVoPage(Page<TemplateField> templateFieldPage);
}
