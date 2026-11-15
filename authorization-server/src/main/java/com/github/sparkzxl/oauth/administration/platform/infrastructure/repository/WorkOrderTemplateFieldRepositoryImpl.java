package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.WorkOrderTemplateFieldMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 工单模板 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Repository
public class WorkOrderTemplateFieldRepositoryImpl extends ServiceImpl<WorkOrderTemplateFieldMapper, WorkOrderTemplateField> implements WorkOrderTemplateFieldRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<Long> idList = ids.stream().filter(Objects::nonNull).mapToLong(Convert::toLong).filter(x -> x != 0L).boxed().collect(Collectors.toList());
        List<WorkOrderTemplateField> workOrderTemplateFieldList = super.listByIds(idList);
        return workOrderTemplateFieldList.stream().collect(Collectors.toMap(WorkOrderTemplateField::getId, WorkOrderTemplateField::getFieldName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Collections.emptyMap();
    }
}
