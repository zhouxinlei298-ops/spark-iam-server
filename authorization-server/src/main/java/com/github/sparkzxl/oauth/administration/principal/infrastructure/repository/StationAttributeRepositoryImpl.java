package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.StationAttributeMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EchoConstant;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 岗位属性 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-30
 */
@Repository(value = EchoConstant.STATION_ATTRIBUTE_BEAN_NAME)
public class StationAttributeRepositoryImpl extends ServiceImpl<StationAttributeMapper, StationAttribute>
        implements StationAttributeRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttributeBatch(ExtendedAttribute extendedAttribute) {
        List<ExtendedAttributeField> fieldList = extendedAttribute.getFieldList();
        if (CollectionUtils.isEmpty(fieldList)) {
            return;
        }
        Long ownerId = extendedAttribute.getOwnerId();
        LambdaQueryWrapper<StationAttribute> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(StationAttribute::getStationId, ownerId);
        List<StationAttribute> organizationAttributes = baseMapper.selectList(lambdaQueryWrapper);
        Map<String, StationAttribute> organizationAttributeMap = organizationAttributes.stream().collect(Collectors.toMap(StationAttribute::getFieldCode, k -> k));
        for (ExtendedAttributeField extendedAttributeField : fieldList) {
            StationAttribute stationAttribute = organizationAttributeMap.get(extendedAttributeField.getFieldCode());
            if (ObjectUtils.isEmpty(stationAttribute)) {
                stationAttribute = new StationAttribute();
                stationAttribute.setStationId(ownerId);
                stationAttribute.setFieldType(extendedAttributeField.getFieldType());
                stationAttribute.setFieldCode(extendedAttributeField.getFieldCode());
                stationAttribute.setFieldName(extendedAttributeField.getFieldName());
                stationAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.insert(stationAttribute);
            } else {
                stationAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.updateById(stationAttribute);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerId(Long ownerId) {
        baseMapper.delete(new LambdaQueryWrapper<StationAttribute>().eq(StationAttribute::getStationId, ownerId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalAttributeByOwnerId(Long ownerId) {
        baseMapper.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerIds(List<Long> ownerIds) {
        baseMapper.delete(new LambdaQueryWrapper<StationAttribute>().in(StationAttribute::getStationId, ownerIds));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        Map<Serializable, Object> fieldListMap = Maps.newHashMap();
        List<Long> ownerIds = ids.stream().filter(Objects::nonNull).mapToLong(Convert::toLong).boxed().collect(Collectors.toList());
        LambdaQueryWrapper<StationAttribute> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(StationAttribute::getStationId, ownerIds);
        List<StationAttribute> attributeList = baseMapper.selectList(queryWrapper);
        Map<Long, List<StationAttribute>> productFieldListMap = attributeList.stream().collect(Collectors
                .groupingBy(StationAttribute::getStationId));
        for (Map.Entry<Long, List<StationAttribute>> entry : productFieldListMap.entrySet()) {
            List<StationAttribute> fieldList = entry.getValue();
            Map<String, Object> jsonObject = new LinkedHashMap<>();
            for (StationAttribute field : fieldList) {
                jsonObject.put(field.getFieldCode(), field.getFieldValue());
            }
            fieldListMap.put(String.valueOf(entry.getKey()), jsonObject);
        }
        return fieldListMap;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return null;
    }
}
