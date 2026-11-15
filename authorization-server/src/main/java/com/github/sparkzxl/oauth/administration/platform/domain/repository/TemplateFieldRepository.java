package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;

/**
 * <p>
 * 模板配置字段 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
public interface TemplateFieldRepository extends IService<TemplateField> {

    /**
     * 根据模板code查询模板字段列表
     *
     * @param templateId 模板id
     * @return List<TemplateField>
     */
    List<TemplateField> listByTemplateId(String templateId);

}
