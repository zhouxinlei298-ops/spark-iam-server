package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleAttributeMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EchoConstant;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 角色属性 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Repository(value = EchoConstant.ROLE_ATTRIBUTE_BEAN_NAME)
public class RoleAttributeRepositoryImpl extends ServiceImpl<RoleAttributeMapper, RoleAttribute>
        implements RoleAttributeRepository, LoadService {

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
        LambdaQueryWrapper<RoleAttribute> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(RoleAttribute::getRoleId, ownerId);
        List<RoleAttribute> organizationAttributes = baseMapper.selectList(lambdaQueryWrapper);
        Map<String, RoleAttribute> organizationAttributeMap = organizationAttributes.stream().collect(Collectors.toMap(RoleAttribute::getFieldCode, k -> k));
        for (ExtendedAttributeField extendedAttributeField : fieldList) {
            RoleAttribute roleAttribute = organizationAttributeMap.get(extendedAttributeField.getFieldCode());
            if (ObjectUtils.isEmpty(roleAttribute)) {
                roleAttribute = new RoleAttribute();
                roleAttribute.setRoleId(ownerId);
                roleAttribute.setFieldType(extendedAttributeField.getFieldType());
                roleAttribute.setFieldCode(extendedAttributeField.getFieldCode());
                roleAttribute.setFieldName(extendedAttributeField.getFieldName());
                roleAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.insert(roleAttribute);
            } else {
                LambdaUpdateWrapper<RoleAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                lambdaUpdateWrapper.set(RoleAttribute::getFieldValue, extendedAttributeField.getFieldValue());
                lambdaUpdateWrapper.eq(RoleAttribute::getId, roleAttribute.getId());
                baseMapper.update(null, lambdaUpdateWrapper);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerId(Long ownerId) {
        baseMapper.delete(new LambdaQueryWrapper<RoleAttribute>().eq(RoleAttribute::getRoleId, ownerId));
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
        baseMapper.delete(new LambdaQueryWrapper<RoleAttribute>().in(RoleAttribute::getRoleId, ownerIds));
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
        LambdaQueryWrapper<RoleAttribute> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(RoleAttribute::getRoleId, ownerIds);
        List<RoleAttribute> attributeList = baseMapper.selectList(queryWrapper);
        Map<Long, List<RoleAttribute>> productFieldListMap = attributeList.stream().collect(Collectors
                .groupingBy(RoleAttribute::getRoleId));
        for (Map.Entry<Long, List<RoleAttribute>> entry : productFieldListMap.entrySet()) {
            List<RoleAttribute> fieldList = entry.getValue();
            Map<String, Object> dataMap = Maps.newHashMap();
            for (RoleAttribute field : fieldList) {
                dataMap.put(field.getFieldCode(), field.getFieldValue());
            }
            Map<String, Object> jsonObject = new LinkedHashMap<>(dataMap);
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
