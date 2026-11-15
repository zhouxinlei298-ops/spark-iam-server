package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.WorkOrderTemplateMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 工单模板 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-05-29
 */
@Repository
public class WorkOrderTemplateRepositoryImpl extends ServiceImpl<WorkOrderTemplateMapper, WorkOrderTemplate> implements WorkOrderTemplateRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<Long> idList = ids.stream().filter(Objects::nonNull).mapToLong(Convert::toLong).filter(x -> x != 0L).boxed().collect(Collectors.toList());
        List<WorkOrderTemplate> workOrderTemplateList = super.listByIds(idList);
        return workOrderTemplateList.stream().collect(Collectors.toMap(WorkOrderTemplate::getId, WorkOrderTemplate::getName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Collections.emptyMap();
    }
}
