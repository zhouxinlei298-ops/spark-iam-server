package org.apollo.oauth.administration.access.application.service;


import com.alibaba.fastjson.JSONObject;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.access.application.service.attribute.ExtendedAttributeHandler;
import org.apollo.oauth.administration.access.application.service.attribute.ExtendedAttributeHandlerFactory;
import org.apollo.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.TemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.*;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.apollo.oauth.administration.shared.domain.model.dto.CustomDTO;
import org.springframework.stereotype.Service;

/**
 * 扩展属性 服务实现类
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:51:19
 */
@Service
public class ExtendedAttributeServiceImpl implements ExtendedAttributeService {

    private final TemplateRepository templateRepository;
    private final TemplateFieldRepository templateFieldRepository;
    private final ExtendedAttributeHandlerFactory handlerFactory;
    private final DynamicProtectedAttributeCatalog dynamicProtectedAttributeCatalog;

    /**
     * ExtendedAttributeServiceImpl构造器。
     *
     * @param templateRepository               模板Repository参数
     * @param templateFieldRepository          模板字段Repository参数
     * @param handlerFactory                   处理器工厂参数
     * @param dynamicProtectedAttributeCatalog dynamic保护属性Catalog参数
     */
    public ExtendedAttributeServiceImpl(TemplateRepository templateRepository,
                                        TemplateFieldRepository templateFieldRepository,
                                        ExtendedAttributeHandlerFactory handlerFactory,
                                        DynamicProtectedAttributeCatalog dynamicProtectedAttributeCatalog) {
        this.templateRepository = templateRepository;
        this.templateFieldRepository = templateFieldRepository;
        this.handlerFactory = handlerFactory;
        this.dynamicProtectedAttributeCatalog = dynamicProtectedAttributeCatalog;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t) {
        Template template = templateRepository.getByTemplateCode(templateCode);
        if (template == null) {
            return;
        }
        ArgumentAssert.notNull(ownerId, "所属对象ID不能为空");
        ExtendedAttribute extendedAttribute = new ExtendedAttribute();
        extendedAttribute.setOwnerId(ownerId);
        List<TemplateField> templateFieldList = templateFieldRepository.listByTemplateId(template.getTemplateId());
        List<ExtendedAttributeField> extendedAttributeFieldList = Lists.newArrayList();
        JSONObject customData = t.getCustomData();
        for (TemplateField templateField : templateFieldList) {
            ExtendedAttributeField extendedAttributeField = new ExtendedAttributeField();
            convertAttributeField(customData, templateField, extendedAttributeField);
            extendedAttributeFieldList.add(extendedAttributeField);
        }
        extendedAttribute.setFieldList(extendedAttributeFieldList);
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.saveAttribute(extendedAttribute);
    }

    private void convertAttributeField(JSONObject customData,
                                       TemplateField templateField,
                                       ExtendedAttributeField extendedAttributeField) {
        String fieldCode = templateField.getFieldCode();
        boolean requestPresent = customData != null && customData.containsKey(fieldCode);
        extendedAttributeField.setFieldType(templateField.getFieldType());
        extendedAttributeField.setFieldCode(fieldCode);
        extendedAttributeField.setFieldName(templateField.getFieldName());
        extendedAttributeField.setRequestPresent(requestPresent);
        String convertValue;
        if (ObjectUtils.isEmpty(customData)) {
            convertValue = null;
        } else {
            if (Objects.equals(templateField.getFieldType(), "JSON")
                    || Objects.equals(templateField.getFieldType(), "JSON_LIST")) {
                Object o = customData.get(fieldCode);
                if (o instanceof String) {
                    convertValue = (String) o;
                } else {
                    convertValue = JsonUtils.getJson().toJson(o);
                }
            } else {
                convertValue = customData.getString(fieldCode);
            }
        }
        DynamicProtectedAttributeMapping protectedMapping = dynamicProtectedAttributeCatalog
                .findByPhysicalCode(ProtectionOwnerType.ORGANIZATION.getCode(), fieldCode);
        if (StringUtils.isEmpty(convertValue)) {
            if (protectedMapping != null) {
                // 受保护动态字段不允许模板默认值进入保护写入；缺失或空值由组织协调器解释为不更新。
                extendedAttributeField.setFieldValue(null);
                extendedAttributeField.setDefaultValueApplied(Boolean.FALSE);
                return;
            }
            convertValue = templateField.getDefaultValue();
            extendedAttributeField.setDefaultValueApplied(StringUtils.isNotEmpty(convertValue));
        }
        extendedAttributeField.setFieldValue(convertValue);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findOwnerIds(String templateCode, List<AttributeCondition> conditionList) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        return handler.findOwnerIds(conditionList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(String templateCode, Long ownerId) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deleteByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(String templateCode, Long ownerId) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deletePhysicalByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(String templateCode, List<Long> ownerIds) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deleteByOwnerIds(ownerIds);
    }
}
