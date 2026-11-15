package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.util.StrUtil;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderFieldValueDTO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplate;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrderTemplateField;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderFieldValueTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderOperationTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderSqlModeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.WorkOrderTemplateFieldRoleEnum;
import org.springframework.stereotype.Component;

/**
 * 工单排序参数校验器。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class WorkOrderParamValidator {

    /**
     * 校验。
     *
     * @param template    模板参数
     * @param fields      字段参数
     * @param fieldValues 字段值参数
     */
    public void validate(WorkOrderTemplate template,
                         List<WorkOrderTemplateField> fields,
                         List<WorkOrderFieldValueDTO> fieldValues) {
        // 校验 fieldCode 匹配
        Set<String> dbFieldCodes = fields.stream().map(WorkOrderTemplateField::getFieldCode).collect(Collectors.toSet());
        Set<String> inputFieldCodes = fieldValues.stream().map(WorkOrderFieldValueDTO::getFieldCode).collect(Collectors.toSet());
        for (String inputCode : inputFieldCodes) {
            if (!dbFieldCodes.contains(inputCode)) {
                throw new IllegalArgumentException("传入的字段不属于该模板: " + inputCode);
            }
        }

        String operationType = template.getOperationType();
        boolean isCustomDelete = WorkOrderOperationTypeEnum.DELETE.getCode().equals(operationType);

        Map<String, String> valueMap = fieldValues.stream()
                .collect(Collectors.toMap(WorkOrderFieldValueDTO::getFieldCode, WorkOrderFieldValueDTO::getFieldValue, (a, b) -> a));

        for (WorkOrderTemplateField field : fields) {
            String value = valueMap.get(field.getFieldCode());
            boolean hasValue = value != null && !value.trim().isEmpty();

            // 必填校验（CUSTOM + DELETE 可选字段跳过）
            if (!hasValue) {
                if (field.getIsRequired() != null && field.getIsRequired() && !isCustomDelete) {
                    throw new IllegalArgumentException("必填字段未填: " + field.getFieldName());
                }
                continue;
            }

            // 字段角色校验
            validateFieldRole(field.getFieldRole(), operationType);

            // 值类型校验
            validateValueType(value, field.getFieldValueType(), field.getFieldCode());
        }

        // UPDATE/DELETE 必须至少有一个 WHERE 条件字段填写了值
        if (WorkOrderOperationTypeEnum.DELETE.getCode().equals(operationType)
                || WorkOrderOperationTypeEnum.UPDATE.getCode().equals(operationType)) {
            ensureWhereHasValue(fields, valueMap, operationType);
        }

        // UPDATE 必须至少有一个 SET 字段填写了值
        if (WorkOrderOperationTypeEnum.UPDATE.getCode().equals(operationType)) {
            ensureSetHasValue(fields, valueMap);
        }

        // QUERY_DRIVEN 模式专属校验
        if (WorkOrderSqlModeEnum.QUERY_DRIVEN.getCode().equals(template.getSqlMode())) {
            validateQueryDrivenMode(template);
        }
    }

    /**
     * QUERY_DRIVEN 模式专属校验：模板必须配置前置查询SQL、主SQL模板，且主SQL必须包含 {{pre.*}} 占位符
     */
    private void validateQueryDrivenMode(WorkOrderTemplate template) {
        if (StrUtil.isBlank(template.getPreQuerySql())) {
            throw new IllegalArgumentException("QUERY_DRIVEN模式必须配置前置查询SQL");
        }
        if (StrUtil.isBlank(template.getContent())) {
            throw new IllegalArgumentException("QUERY_DRIVEN模式必须配置主执行SQL模板");
        }
        if (!template.getContent().contains("{{pre.")) {
            throw new IllegalArgumentException("QUERY_DRIVEN模式的主执行SQL必须包含 {{pre.columnName}} 占位符");
        }
    }

    private void validateFieldRole(String fieldRole, String operationType) {
        if (WorkOrderOperationTypeEnum.DELETE.getCode().equals(operationType)) {
            if (!WorkOrderTemplateFieldRoleEnum.WHERE.getCode().equals(fieldRole)) {
                throw new IllegalArgumentException("DELETE 模板只允许 WHERE 角色字段");
            }
        } else if (WorkOrderOperationTypeEnum.UPDATE.getCode().equals(operationType)) {
            if (!WorkOrderTemplateFieldRoleEnum.SET.getCode().equals(fieldRole)
                    && !WorkOrderTemplateFieldRoleEnum.WHERE.getCode().equals(fieldRole)) {
                throw new IllegalArgumentException("UPDATE 模板只允许 SET 和 WHERE 角色字段");
            }
        } else if (WorkOrderOperationTypeEnum.INSERT.getCode().equals(operationType)) {
            if (!WorkOrderTemplateFieldRoleEnum.COLUMN.getCode().equals(fieldRole)) {
                throw new IllegalArgumentException("INSERT 模板只允许 COLUMN 角色字段");
            }
        }
    }

    private void ensureWhereHasValue(List<WorkOrderTemplateField> fields,
                                     Map<String, String> valueMap, String operationType) {
        boolean hasWhereValue = fields.stream()
                .filter(f -> WorkOrderTemplateFieldRoleEnum.WHERE.getCode().equals(f.getFieldRole()))
                .anyMatch(f -> {
                    String value = valueMap.get(f.getFieldCode());
                    return value != null && !value.trim().isEmpty();
                });
        if (!hasWhereValue) {
            throw new IllegalArgumentException(
                    WorkOrderOperationTypeEnum.getValue(operationType) + " 操作必须至少填写一个 WHERE 条件字段");
        }
    }

    private void ensureSetHasValue(List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        boolean hasSetValue = fields.stream()
                .filter(f -> WorkOrderTemplateFieldRoleEnum.SET.getCode().equals(f.getFieldRole()))
                .anyMatch(f -> {
                    String value = valueMap.get(f.getFieldCode());
                    return value != null && !value.trim().isEmpty();
                });
        if (!hasSetValue) {
            throw new IllegalArgumentException("UPDATE 操作必须至少填写一个 SET 字段值");
        }
    }

    private void validateValueType(String value, String fieldValueType, String fieldCode) {
        if (WorkOrderFieldValueTypeEnum.NUMBER.getCode().equals(fieldValueType)) {
            // 多值场景: 逐个校验
            String[] parts = value.split(",");
            for (String part : parts) {
                if (!part.trim().matches("-?\\d+(\\.\\d+)?")) {
                    throw new IllegalArgumentException("字段 [" + fieldCode + "] 的值类型应为数字: " + part);
                }
            }
        } else if (WorkOrderFieldValueTypeEnum.DATE.getCode().equals(fieldValueType)) {
            String[] parts = value.split(",");
            for (String part : parts) {
                try {
                    LocalDate.parse(part.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                } catch (DateTimeParseException e) {
                    try {
                        LocalDate.parse(part.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    } catch (DateTimeParseException ex) {
                        throw new IllegalArgumentException("字段 [" + fieldCode + "] 的值类型应为日期(yyyy-MM-dd): " + part);
                    }
                }
            }
        }
    }
}
