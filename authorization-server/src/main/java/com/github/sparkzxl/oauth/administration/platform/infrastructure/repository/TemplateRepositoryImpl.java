package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.TemplateMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 模板配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Repository
public class TemplateRepositoryImpl extends ServiceImpl<TemplateMapper, Template> implements TemplateRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public Template getByTemplateCode(String templateCode) {
        return baseMapper.selectOne(new LambdaQueryWrapper<Template>()
                .eq(Template::getTemplateCode, templateCode));
    }
}
