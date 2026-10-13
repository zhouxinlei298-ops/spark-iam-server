package org.apollo.oauth.administration.organization.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.domain.service.OrganizationProtectedAttributeReadMasker;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.organization.infrastructure.mapper.OrganizationAttributeMapper;
import org.apollo.oauth.administration.shared.domain.constant.EchoConstant;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 组织属性 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Repository(value = EchoConstant.ORGANIZATION_ATTRIBUTE_BEAN_NAME)
public class OrganizationAttributeRepositoryImpl extends ServiceImpl<OrganizationAttributeMapper, OrganizationAttribute>
        implements OrganizationAttributeRepository, LoadService {

    private final OrganizationProtectedAttributeReadMasker protectedAttributeReadMasker;

    /**
     * OrganizationAttributeRepositoryImpl构造器。
     *
     * @param protectedAttributeReadMasker 保护属性读取Masker参数
     */
    @Autowired
    public OrganizationAttributeRepositoryImpl(OrganizationProtectedAttributeReadMasker protectedAttributeReadMasker) {
        this.protectedAttributeReadMasker = protectedAttributeReadMasker;
    }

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
        LambdaQueryWrapper<OrganizationAttribute> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(OrganizationAttribute::getOrganizationId, ownerId);
        List<OrganizationAttribute> organizationAttributes = baseMapper.selectList(lambdaQueryWrapper);
        Map<String, OrganizationAttribute> organizationAttributeMap = organizationAttributes.stream().collect(Collectors.toMap(OrganizationAttribute::getFieldCode, k -> k));
        for (ExtendedAttributeField extendedAttributeField : fieldList) {
            OrganizationAttribute organizationAttribute = organizationAttributeMap.get(extendedAttributeField.getFieldCode());
            if (ObjectUtils.isEmpty(organizationAttribute)) {
                organizationAttribute = new OrganizationAttribute();
                organizationAttribute.setOrganizationId(ownerId);
                organizationAttribute.setFieldType(extendedAttributeField.getFieldType());
                organizationAttribute.setFieldCode(extendedAttributeField.getFieldCode());
                organizationAttribute.setFieldName(extendedAttributeField.getFieldName());
                organizationAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.insert(organizationAttribute);
            } else {
                LambdaUpdateWrapper<OrganizationAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                lambdaUpdateWrapper.set(OrganizationAttribute::getFieldValue, extendedAttributeField.getFieldValue());
                lambdaUpdateWrapper.eq(OrganizationAttribute::getId, organizationAttribute.getId());
                baseMapper.update(null, lambdaUpdateWrapper);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerId(Long ownerId) {
        baseMapper.delete(new LambdaQueryWrapper<OrganizationAttribute>().eq(OrganizationAttribute::getOrganizationId, ownerId));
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
        baseMapper.delete(new LambdaQueryWrapper<OrganizationAttribute>().in(OrganizationAttribute::getOrganizationId, ownerIds));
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
        LambdaQueryWrapper<OrganizationAttribute> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(OrganizationAttribute::getOrganizationId, ownerIds);
        List<OrganizationAttribute> attributeList = baseMapper.selectList(queryWrapper);
        attributeList = protectedAttributeReadMasker.maskComplete(attributeList);
        Map<Long, List<OrganizationAttribute>> productFieldListMap = attributeList.stream().collect(Collectors
                .groupingBy(OrganizationAttribute::getOrganizationId));
        for (Map.Entry<Long, List<OrganizationAttribute>> entry : productFieldListMap.entrySet()) {
            List<OrganizationAttribute> fieldList = entry.getValue();
            Map<String, Object> dataMap = Maps.newHashMap();
            for (OrganizationAttribute field : fieldList) {
                dataMap.put(field.getFieldCode(), field.getFieldValue());
            }
            JSONObject jsonObject = new JSONObject(dataMap);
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
