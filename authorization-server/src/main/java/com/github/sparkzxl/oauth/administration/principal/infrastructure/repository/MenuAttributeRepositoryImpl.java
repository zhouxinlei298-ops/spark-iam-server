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
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.MenuAttributeMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EchoConstant;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 菜单属性 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Repository(value = EchoConstant.MENU_ATTRIBUTE_BEAN_NAME)
public class MenuAttributeRepositoryImpl extends ServiceImpl<MenuAttributeMapper, MenuAttribute>
        implements MenuAttributeRepository, LoadService {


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
        LambdaQueryWrapper<MenuAttribute> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(MenuAttribute::getMenuId, ownerId);
        List<MenuAttribute> menuAttributes = baseMapper.selectList(lambdaQueryWrapper);
        Map<String, MenuAttribute> menuAttributeMap = menuAttributes.stream().collect(Collectors.toMap(MenuAttribute::getFieldCode, k -> k));
        for (ExtendedAttributeField extendedAttributeField : fieldList) {
            MenuAttribute menuAttribute = menuAttributeMap.get(extendedAttributeField.getFieldCode());
            if (ObjectUtils.isEmpty(menuAttribute)) {
                menuAttribute = new MenuAttribute();
                menuAttribute.setMenuId(ownerId);
                menuAttribute.setFieldType(extendedAttributeField.getFieldType());
                menuAttribute.setFieldCode(extendedAttributeField.getFieldCode());
                menuAttribute.setFieldName(extendedAttributeField.getFieldName());
                menuAttribute.setFieldValue(extendedAttributeField.getFieldValue());
                baseMapper.insert(menuAttribute);
            } else {
                LambdaUpdateWrapper<MenuAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                lambdaUpdateWrapper.set(MenuAttribute::getFieldValue, extendedAttributeField.getFieldValue());
                lambdaUpdateWrapper.eq(MenuAttribute::getId, menuAttribute.getId());
                baseMapper.update(null, lambdaUpdateWrapper);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteAttributeByOwnerId(Long ownerId) {
        baseMapper.delete(new LambdaQueryWrapper<MenuAttribute>().eq(MenuAttribute::getMenuId, ownerId));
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
        baseMapper.delete(new LambdaQueryWrapper<MenuAttribute>().in(MenuAttribute::getMenuId, ownerIds));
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
        LambdaQueryWrapper<MenuAttribute> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(MenuAttribute::getMenuId, ownerIds);
        List<MenuAttribute> attributeList = baseMapper.selectList(queryWrapper);
        Map<Long, List<MenuAttribute>> productFieldListMap = attributeList.stream().collect(Collectors
                .groupingBy(MenuAttribute::getMenuId));
        for (Map.Entry<Long, List<MenuAttribute>> entry : productFieldListMap.entrySet()) {
            List<MenuAttribute> fieldList = entry.getValue();
            Map<String, Object> dataMap = Maps.newHashMap();
            for (MenuAttribute field : fieldList) {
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
