package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
     * 属性表中主体ID列名（如 user_id / organization_id），用于批量回显查询。
     *
     * @return 列名字符串
     */
    protected abstract String ownerIdColumn();

    /**
     * 读取属性行的字段编码。
     *
     * @param row 属性行参数
     * @return 字段编码
     */
    protected abstract String fieldCodeOf(T row);

    /**
     * 读取属性行的取值。
     *
     * @param row 属性行参数
     * @return 取值
     */
    protected abstract String fieldValueOf(T row);

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean existsDuplicateValue(Long excludeOwnerId, String fieldCode, String value) {
        // 属性表 field_code/field_value 列名在各主体属性表中一致；租户范围由租户拦截条件保证
        List<T> attributeList = getAttributeRepository()
                .list(new QueryWrapper<T>().eq("field_code", fieldCode).eq("field_value", value));
        return attributeList.stream()
                .map(ownerIdExtractor())
                .filter(Objects::nonNull)
                .anyMatch(ownerId -> !Objects.equals(ownerId, excludeOwnerId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, Map<String, Object>> loadAttributeValues(List<Long> ownerIds) {
        if (ownerIds == null || ownerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<T> attributeList = getAttributeRepository()
                .list(new QueryWrapper<T>().in(ownerIdColumn(), ownerIds));
        if (attributeList == null || attributeList.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Map<String, Object>> result = new HashMap<>();
        for (T row : attributeList) {
            Long ownerId = ownerIdExtractor().apply(row);
            String fieldCode = fieldCodeOf(row);
            if (ownerId == null || fieldCode == null) {
                continue;
            }
            result.computeIfAbsent(ownerId, key -> new HashMap<>())
                    .put(fieldCode, fieldValueOf(row));
        }
        return result;
    }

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
