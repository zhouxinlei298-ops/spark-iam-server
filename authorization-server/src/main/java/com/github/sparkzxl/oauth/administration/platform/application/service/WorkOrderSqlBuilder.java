package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.StrUtil;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * 工单排序Sql构建器。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class WorkOrderSqlBuilder {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("#\\{(\\w+)}");
    private static final Pattern IDENTIFIER_PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{(\\w+)}");
    private static final Pattern IDENTIFIER_SAFE_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");
    private static final Pattern CONDITIONAL_BLOCK_PATTERN = Pattern.compile("\\{\\{#(\\w+)\\}\\}(.*?)\\{\\{/\\1\\}\\}", Pattern.DOTALL);
    private static final String ALWAYS_TRUE = "1=1";

    /**
     * 构建Sql。
     *
     * @param template    模板参数
     * @param fields      字段参数
     * @param fieldValues 字段值参数
     * @return 字符串结果
     */
    public String buildSql(WorkOrderTemplate template,
                           List<WorkOrderTemplateField> fields,
                           List<WorkOrderFieldValueDTO> fieldValues) {
        String sqlMode = template.getSqlMode();
        if (WorkOrderSqlModeEnum.STRUCTURED.getCode().equals(sqlMode)) {
            return buildStructuredSql(template, fields, fieldValues);
        } else if (WorkOrderSqlModeEnum.QUERY_DRIVEN.getCode().equals(sqlMode)) {
            // QUERY_DRIVEN 模式：主SQL使用模板变量替换（与CUSTOM相同），{{pre.*}} 占位符在执行时由前置查询结果替换
            validatePreQueryMode(template);
            return buildCustomSql(template, fields, fieldValues);
        } else {
            return buildCustomSql(template, fields, fieldValues);
        }
    }

    /**
     * 校验 QUERY_DRIVEN 模式的必要配置
     */
    private void validatePreQueryMode(WorkOrderTemplate template) {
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

    private String buildStructuredSql(WorkOrderTemplate template,
                                      List<WorkOrderTemplateField> fields,
                                      List<WorkOrderFieldValueDTO> fieldValues) {
        String operationType = template.getOperationType();
        String tableName = template.getTableName();
        Map<String, String> valueMap = toValueMap(fieldValues);

        if (WorkOrderOperationTypeEnum.DELETE.getCode().equals(operationType)) {
            return buildDeleteSql(tableName, fields, valueMap);
        } else if (WorkOrderOperationTypeEnum.UPDATE.getCode().equals(operationType)) {
            return buildUpdateSql(tableName, fields, valueMap);
        } else if (WorkOrderOperationTypeEnum.INSERT.getCode().equals(operationType)) {
            return buildInsertSql(tableName, fields, valueMap);
        }
        throw new IllegalArgumentException("不支持的操作类型: " + operationType);
    }

    private String buildDeleteSql(String tableName, List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        List<WorkOrderTemplateField> whereFields = filterByRole(fields, WorkOrderTemplateFieldRoleEnum.WHERE.getCode());
        String whereClause = buildWhereClause(whereFields, valueMap);
        return StrFormatter.format("DELETE FROM {} WHERE {}", tableName, whereClause);
    }

    private String buildUpdateSql(String tableName, List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        List<WorkOrderTemplateField> setFields = filterByRole(fields, WorkOrderTemplateFieldRoleEnum.SET.getCode());
        List<WorkOrderTemplateField> whereFields = filterByRole(fields, WorkOrderTemplateFieldRoleEnum.WHERE.getCode());

        String setClause = setFields.stream()
                .map(f -> StrFormatter.format("{} = {}", f.getFieldCode(), quoteValue(valueMap.get(f.getFieldCode()), f.getFieldValueType())))
                .collect(Collectors.joining(", "));

        String whereClause = buildWhereClause(whereFields, valueMap);
        return StrFormatter.format("UPDATE {} SET {} WHERE {}", tableName, setClause, whereClause);
    }

    private String buildInsertSql(String tableName, List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        List<WorkOrderTemplateField> columnFields = filterByRole(fields, WorkOrderTemplateFieldRoleEnum.COLUMN.getCode());
        String columns = columnFields.stream().map(WorkOrderTemplateField::getFieldCode).collect(Collectors.joining(", "));
        String values = columnFields.stream()
                .map(f -> quoteValue(valueMap.get(f.getFieldCode()), f.getFieldValueType()))
                .collect(Collectors.joining(", "));
        return StrFormatter.format("INSERT INTO {} ({}) VALUES ({})", tableName, columns, values);
    }

    /**
     * 构建前置查询SQL（仅CUSTOM模式使用）
     * 对前置查询SQL模板执行与主SQL相同的模板变量替换逻辑
     *
     * @param template    工单模板（包含 preQuerySql）
     * @param fields      模板字段定义
     * @param fieldValues 字段值
     * @return 解析后的前置查询SQL，如果模板未配置前置查询则返回 null
     */
    public String buildPreQuerySql(WorkOrderTemplate template,
                                   List<WorkOrderTemplateField> fields,
                                   List<WorkOrderFieldValueDTO> fieldValues) {
        // A-05（2026-11-05）：前置查询只允许 QUERY_DRIVEN 模式——堵住 STRUCTURED/CUSTOM
        // 模板携带 preQuerySql 的旁路（此前只判非空）
        if (!WorkOrderSqlModeEnum.QUERY_DRIVEN.getCode().equals(template.getSqlMode())) {
            return null;
        }
        String preQuery = template.getPreQuerySql();
        if (StrUtil.isBlank(preQuery)) {
            return null;
        }
        Map<String, String> valueMap = toValueMap(fieldValues);
        return resolveTemplateVariables(preQuery, fields, valueMap);
    }

    private String buildCustomSql(WorkOrderTemplate template,
                                  List<WorkOrderTemplateField> fields,
                                  List<WorkOrderFieldValueDTO> fieldValues) {
        Map<String, String> valueMap = toValueMap(fieldValues);
        return resolveTemplateVariables(template.getContent(), fields, valueMap);
    }

    /**
     * 解析模板中的占位符变量，包括 {{WHERE}}、{{SET}}、条件块、#{fieldName}、${fieldName}
     *
     * @param content  模板内容（主SQL模板或前置查询SQL模板）
     * @param fields   模板字段定义
     * @param valueMap 字段值映射
     * @return 解析后的SQL
     */
    private String resolveTemplateVariables(String content,
                                            List<WorkOrderTemplateField> fields,
                                            Map<String, String> valueMap) {
        Map<String, WorkOrderTemplateField> fieldMap = fields.stream()
                .collect(Collectors.toMap(WorkOrderTemplateField::getFieldCode, f -> f));

        // 第一步：处理自动聚合关键字 {{WHERE}}、{{SET}}
        if (content.contains("{{WHERE}}")) {
            content = content.replace("{{WHERE}}", buildAutoWhere(fields, valueMap));
        }
        if (content.contains("{{SET}}")) {
            content = content.replace("{{SET}}", buildAutoSet(fields, valueMap));
        }

        // 第二步：处理条件块 {{#fieldCode}}...{{/fieldCode}}
        // 字段有值 → 保留块内容；字段无值 → 移除整个块
        Matcher blockMatcher = CONDITIONAL_BLOCK_PATTERN.matcher(content);
        StringBuffer blockSb = new StringBuffer();
        while (blockMatcher.find()) {
            String fieldCode = blockMatcher.group(1);
            String blockContent = blockMatcher.group(2);
            String value = valueMap.get(fieldCode);
            String replacement = StrUtil.isNotBlank(value) ? Matcher.quoteReplacement(blockContent) : "";
            blockMatcher.appendReplacement(blockSb, replacement);
        }
        blockMatcher.appendTail(blockSb);
        content = blockSb.toString();

        // 第三步：替换 #{fieldName} 参数值占位符
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(content);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String fieldCode = matcher.group(1);
            WorkOrderTemplateField fieldDef = fieldMap.get(fieldCode);
            String replacement;
            if (fieldDef == null) {
                throw new IllegalArgumentException("模板中引用了未定义的字段: " + fieldCode);
            }
            String value = valueMap.get(fieldCode);
            if (StrUtil.isBlank(value)) {
                if (fieldDef.getIsRequired() != null && fieldDef.getIsRequired()) {
                    throw new IllegalArgumentException("必填字段未填: " + fieldDef.getFieldName());
                }
                // 可选字段未填，跳过（替换为空）
                replacement = "";
            } else if (StrUtil.isNotBlank(fieldDef.getConditionTemplate())) {
                // 使用 conditionTemplate 生成完整表达式
                replacement = resolveConditionTemplate(fieldDef.getConditionTemplate(), value, fieldDef.getFieldValueType());
            } else {
                // 无 conditionTemplate，直接处理值
                replacement = quoteValue(value, fieldDef.getFieldValueType());
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);

        // 替换 ${fieldName} 标识符占位符
        String result = sb.toString();
        matcher = IDENTIFIER_PLACEHOLDER_PATTERN.matcher(result);
        sb = new StringBuffer();
        while (matcher.find()) {
            String identifier = matcher.group(1);
            if (!IDENTIFIER_SAFE_PATTERN.matcher(identifier).matches()) {
                throw new IllegalArgumentException("非法标识符: " + identifier);
            }
            String identifierValue = valueMap.get(identifier);
            if (StrUtil.isBlank(identifierValue)) {
                throw new IllegalArgumentException("标识符占位符 ${" + identifier + "} 未提供值");
            }
            if (!IDENTIFIER_SAFE_PATTERN.matcher(identifierValue).matches()) {
                throw new IllegalArgumentException("标识符值包含非法字符: " + identifierValue);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(identifierValue));
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    private String resolveConditionTemplate(String conditionTemplate, String value, String fieldValueType) {
        if (conditionTemplate.contains("{values}")) {
            // 多值展开: 'a','b','c'
            String expandedValues = expandValues(value, fieldValueType);
            return conditionTemplate.replace("{values}", expandedValues);
        } else if (conditionTemplate.contains("{value}")) {
            // 单值
            String quotedValue = quoteValue(value, fieldValueType);
            return conditionTemplate.replace("{value}", quotedValue);
        }
        return conditionTemplate;
    }

    private String expandValues(String value, String fieldValueType) {
        String[] parts = value.split(",");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(quoteValue(parts[i].trim(), fieldValueType));
        }
        return sb.toString();
    }

    private String quoteValue(String value, String fieldValueType) {
        if (value == null) {
            return "NULL";
        }
        if (WorkOrderFieldValueTypeEnum.NUMBER.getCode().equals(fieldValueType)) {
            if (!value.matches("-?\\d+(\\.\\d+)?")) {
                throw new IllegalArgumentException("NUMBER类型值不合法: " + value);
            }
            return value;
        }
        // STRING 和 DATE 都加引号，防注入转义单引号
        String escaped = value.replace("'", "''");
        return "'" + escaped + "'";
    }

    private String buildWhereClause(List<WorkOrderTemplateField> whereFields, Map<String, String> valueMap) {
        return whereFields.stream()
                .map(f -> {
                    String value = valueMap.get(f.getFieldCode());
                    String conditionTemplate = f.getConditionTemplate();
                    if (StrUtil.isNotBlank(conditionTemplate)) {
                        return resolveConditionTemplate(conditionTemplate, value, f.getFieldValueType());
                    }
                    if (value.contains(",")) {
                        return StrFormatter.format("{} IN ({})", f.getFieldCode(), expandValues(value, f.getFieldValueType()));
                    }
                    return StrFormatter.format("{} = {}", f.getFieldCode(), quoteValue(value, f.getFieldValueType()));
                })
                .collect(Collectors.joining(" AND "));
    }

    private Map<String, String> toValueMap(List<WorkOrderFieldValueDTO> fieldValues) {
        return fieldValues.stream()
                .collect(Collectors.toMap(WorkOrderFieldValueDTO::getFieldCode, WorkOrderFieldValueDTO::getFieldValue, (a, b) -> a));
    }

    private List<WorkOrderTemplateField> filterByRole(List<WorkOrderTemplateField> fields, String role) {
        return fields.stream().filter(f -> role.equals(f.getFieldRole())).collect(Collectors.toList());
    }

    private String buildAutoWhere(List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        return fields.stream()
                .filter(f -> WorkOrderTemplateFieldRoleEnum.WHERE.getCode().equals(f.getFieldRole()))
                .filter(f -> StrUtil.isNotBlank(valueMap.get(f.getFieldCode())))
                .map(f -> resolveConditionTemplate(f.getConditionTemplate(), valueMap.get(f.getFieldCode()), f.getFieldValueType()))
                .collect(Collectors.joining(" AND "));
    }

    private String buildAutoSet(List<WorkOrderTemplateField> fields, Map<String, String> valueMap) {
        return fields.stream()
                .filter(f -> WorkOrderTemplateFieldRoleEnum.SET.getCode().equals(f.getFieldRole()))
                .filter(f -> StrUtil.isNotBlank(valueMap.get(f.getFieldCode())))
                .map(f -> f.getFieldCode() + " = " + quoteValue(valueMap.get(f.getFieldCode()), f.getFieldValueType()))
                .collect(Collectors.joining(", "));
    }
}
