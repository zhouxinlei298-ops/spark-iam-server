package org.apollo.oauth.administration.principal.application.service;


import com.alibaba.fastjson.JSONObject;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandler;
import org.apollo.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandlerFactory;
import org.apollo.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.TemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.*;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.apollo.oauth.sharedkernel.common.AttributeCondition;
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

    /**
     * ExtendedAttributeServiceImpl构造器。
     *
     * @param templateRepository               模板Repository参数
     * @param templateFieldRepository          模板字段Repository参数
     * @param handlerFactory                   处理器工厂参数
     */
    public ExtendedAttributeServiceImpl(TemplateRepository templateRepository,
                                        TemplateFieldRepository templateFieldRepository,
                                        ExtendedAttributeHandlerFactory handlerFactory) {
        this.templateRepository = templateRepository;
        this.templateFieldRepository = templateFieldRepository;
        this.handlerFactory = handlerFactory;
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
        extendedAttributeField.setFieldType(templateField.getFieldType());
        extendedAttributeField.setFieldCode(fieldCode);
        extendedAttributeField.setFieldName(templateField.getFieldName());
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
        if (StringUtils.isEmpty(convertValue)) {
            convertValue = templateField.getDefaultValue();
        }
        extendedAttributeField.setFieldValue(convertValue);
        checkAttributeValue(templateField, extendedAttributeField.getFieldValue());
    }

    /** 数值型字段类型，取值必须可解析为数字；与模板字段服务的定义保持一致 */
    private static final List<String> NUMERIC_FIELD_TYPES = Lists.newArrayList("NUM", "MONEY", "FLOAT");

    /** 数值取值规则 */
    private static final String NUMERIC_VALUE_PATTERN = "-?\\d+(\\.\\d+)?";

    /**
     * 校验单个扩展属性取值，字段 schema 的必填/正则/数值约束在此强制生效。
     *
     * <p>正则使用部分匹配（find），与前端 antd pattern 规则的 test 语义保持一致。</p>
     *
     * @param templateField 模板字段参数
     * @param value         属性取值参数，已应用默认值
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void checkAttributeValue(TemplateField templateField, String value) {
        String fieldLabel = StringUtils.defaultIfBlank(templateField.getDisplayName(), templateField.getFieldName());
        if (StringUtils.isBlank(value)) {
            if (!Boolean.TRUE.equals(templateField.getAllowNull())) {
                throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」不允许为空，请填写后再保存");
            }
            return;
        }
        if (NUMERIC_FIELD_TYPES.contains(templateField.getFieldType()) && !value.matches(NUMERIC_VALUE_PATTERN)) {
            throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」必须为数字");
        }
        if (StringUtils.isNotBlank(templateField.getPatternRegexp())
                && !Pattern.compile(templateField.getPatternRegexp()).matcher(value).find()) {
            throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」不符合填写规则");
        }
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
