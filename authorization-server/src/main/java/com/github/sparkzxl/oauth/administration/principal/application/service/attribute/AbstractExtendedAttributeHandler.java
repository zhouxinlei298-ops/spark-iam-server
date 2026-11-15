package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.query.ExtendedAttributeQueryConditionBuilder;

/**
 * 扩展属性策略抽象基类，封装 findOwnerIds 的通用逻辑
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public abstract class AbstractExtendedAttributeHandler<T> implements ExtendedAttributeHandler {

    protected abstract IService<T> getAttributeRepository();

    protected abstract Function<T, Long> ownerIdExtractor();

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findOwnerIds(List<AttributeCondition> conditionList) {
        ExtendedAttributeQueryConditionBuilder.validate(conditionList);
        if (conditionList == null || conditionList.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> matchedIds = null;
        for (AttributeCondition condition : conditionList) {
            QueryWrapper<T> queryWrapper = ExtendedAttributeQueryConditionBuilder
                    .append(new QueryWrapper<>(), condition);
            List<T> attributeList = getAttributeRepository().list(queryWrapper);
            if (attributeList == null || attributeList.isEmpty()) {
                return Collections.emptyList();
            }

            Set<Long> currentIds = attributeList.stream()
                    .map(ownerIdExtractor())
                    .filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            if (currentIds.isEmpty()) {
                return Collections.emptyList();
            }
            if (matchedIds == null) {
                matchedIds = currentIds;
            } else {
                matchedIds.retainAll(currentIds);
                if (matchedIds.isEmpty()) {
                    return Collections.emptyList();
                }
            }
        }
        return matchedIds == null ? Collections.emptyList() : new ArrayList<>(matchedIds);
    }
}
