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
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserAttributeMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EchoConstant;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户属性 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Repository(value = EchoConstant.USER_ATTRIBUTE_BEAN_NAME)
public class UserAttributeRepositoryImpl extends ServiceImpl<UserAttributeMapper, UserAttribute>
        implements UserAttributeRepository, LoadService {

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
        LambdaQueryWrapper<UserAttribute> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(UserAttribute::getUserId, ownerId);
        List<UserAttribute> organizationAttributes = baseMapper.selectList(lambdaQueryWrapper);
        Map<String, UserAttribute> organizationAttributeMap = organizationAttributes.stream().collect(Collectors.toMap(UserAttribute::getFieldCode, k -> k));
        for (ExtendedAttributeField extendedAttributeField : fieldList) {
            UserAttribute userAttribute = organizationAttributeMap.get(extendedAttributeField.getFieldCode());
            if (ObjectUtils.isEmpty(userAttribute)) {
                userAttribute = new UserAttribute();
                userAttribute.setUserId(ownerId);
                userAttribute.setFieldType(extendedAttributeField.getFieldType());
                userAttribute.setFieldCode(extendedAttributeField.getFieldCode());
                userAttribute.setFieldName(extendedAttributeField.getFieldName());
                userAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.insert(userAttribute);
            } else {
                LambdaUpdateWrapper<UserAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                lambdaUpdateWrapper.set(UserAttribute::getFieldValue, extendedAttributeField.getFieldValue());
                lambdaUpdateWrapper.eq(UserAttribute::getId, userAttribute.getId());
                baseMapper.update(null, lambdaUpdateWrapper);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerId(Long ownerId) {
        baseMapper.delete(new LambdaQueryWrapper<UserAttribute>().eq(UserAttribute::getUserId, ownerId));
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
        baseMapper.delete(new LambdaQueryWrapper<UserAttribute>().in(UserAttribute::getUserId, ownerIds));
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
        LambdaQueryWrapper<UserAttribute> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(UserAttribute::getUserId, ownerIds);
        List<UserAttribute> attributeList = baseMapper.selectList(queryWrapper);
        Map<Long, List<UserAttribute>> productFieldListMap = attributeList.stream().collect(Collectors
                .groupingBy(UserAttribute::getUserId));
        for (Map.Entry<Long, List<UserAttribute>> entry : productFieldListMap.entrySet()) {
            List<UserAttribute> fieldList = entry.getValue();
            Map<String, Object> dataMap = Maps.newHashMap();
            for (UserAttribute field : fieldList) {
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
