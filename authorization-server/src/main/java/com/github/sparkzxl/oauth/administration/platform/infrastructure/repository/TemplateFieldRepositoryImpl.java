package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.TemplateFieldMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 模板配置字段 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Repository
public class TemplateFieldRepositoryImpl extends ServiceImpl<TemplateFieldMapper, TemplateField> implements TemplateFieldRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TemplateField> listByTemplateId(String templateId) {
        return baseMapper.selectList(new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, templateId));
    }
}
