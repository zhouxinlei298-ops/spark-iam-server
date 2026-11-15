package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;

/**
 * <p>
 * 模板配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
public interface TemplateRepository extends IService<Template> {

    /**
     * 根据code查询模板
     *
     * @param templateCode 模板code
     * @return Template
     */
    Template getByTemplateCode(String templateCode);

}
