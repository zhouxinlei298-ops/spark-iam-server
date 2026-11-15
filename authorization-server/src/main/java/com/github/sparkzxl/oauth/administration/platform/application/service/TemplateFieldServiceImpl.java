package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.TemplateFieldConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TemplateFieldService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 模板配置字段 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateFieldServiceImpl implements TemplateFieldService {

    private final TemplateFieldRepository templateFieldRepository;
    private final TemplateRepository templateRepository;
    private final TemplateSubjectDefaultsService templateSubjectDefaultsService;

    /**
     * 分页条件查询
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @param page 分页入参
     * @return Page<TemplateFieldVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public Page<TemplateFieldVO> page(Page<TemplateField> page, TemplateFieldDTO templateFieldDto) {
        queryPageCheck(templateFieldDto);
        TemplateField templateField = convertPageQueryTemplateField(templateFieldDto);
        QueryWrapper<TemplateField> queryWrapper = new QueryWrapper<>(templateField);
        buildPageQueryWrapper(templateField, queryWrapper);
        Page<TemplateField> templateFieldPage = templateFieldRepository.page(page, queryWrapper);
        return enhancePageResult(convertTemplateFieldVoPage(templateFieldPage));
    }

    /**
     * 分页条件检查
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryPageCheck(TemplateFieldDTO templateFieldDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @return TemplateField
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateField convertPageQueryTemplateField(TemplateFieldDTO templateFieldDto) {
        return TemplateFieldConvert.INSTANCE.convertTemplateField(templateFieldDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param templateField 模板配置字段
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildPageQueryWrapper(TemplateField templateField, QueryWrapper<TemplateField> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param templateFieldVoPage 分页显示VO
     * @return Page<TemplateField>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Page<TemplateFieldVO> enhancePageResult(Page<TemplateFieldVO> templateFieldVoPage) {
        templateFieldVoPage.getRecords().forEach(templateFieldVO -> {
        });
        return templateFieldVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<TemplateField>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Page<TemplateFieldVO> convertTemplateFieldVoPage(Page<TemplateField> page) {
        return TemplateFieldConvert.INSTANCE.convertTemplateFieldVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @return List<TemplateFieldVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public List<TemplateFieldVO> list(TemplateFieldDTO templateFieldDto) {
        queryListCheck(templateFieldDto);
        TemplateField templateField = convertTemplateFieldListQuery(templateFieldDto);
        QueryWrapper<TemplateField> queryWrapper = new QueryWrapper<>(templateField);
        buildListQueryWrapper(templateField, queryWrapper);
        List<TemplateField> templateFieldList = templateFieldRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TemplateFieldVO> templateFieldVoList = convertTemplateFieldVoList(templateFieldList);
        return enhanceListResult(templateFieldVoList);
    }

    /**
     * 集合条件检查
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryListCheck(TemplateFieldDTO templateFieldDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param templateFieldDto 模板配置字段DTO对象
     * @return Page<TemplateField>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateField convertTemplateFieldListQuery(TemplateFieldDTO templateFieldDto) {
        return TemplateFieldConvert.INSTANCE.convertTemplateField(templateFieldDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param templateField 模板配置字段
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildListQueryWrapper(TemplateField templateField, QueryWrapper<TemplateField> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param templateFieldList 模板配置字段列表
     * @return List<TemplateFieldVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    public List<TemplateFieldVO> convertTemplateFieldVoList(List<TemplateField> templateFieldList) {
        return TemplateFieldConvert.INSTANCE.convertTemplateFieldVoList(templateFieldList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param templateFieldVoList 模板配置字段VO列表
     * @return List<TemplateField>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private List<TemplateFieldVO> enhanceListResult(List<TemplateFieldVO> templateFieldVoList) {
        templateFieldVoList.forEach(templateFieldVO -> {
        });
        return templateFieldVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TemplateFieldVO
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public TemplateFieldVO getById(Long id) {
        TemplateField templateField = templateFieldRepository.getById(id);
        TemplateFieldVO templateFieldVo = convertTemplateFieldVo(templateField);
        return enhanceResult(templateFieldVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param templateField 模板配置字段
     * @return TemplateFieldVO
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateFieldVO convertTemplateFieldVo(TemplateField templateField) {
        return TemplateFieldConvert.INSTANCE.convertTemplateFieldVo(templateField);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param templateFieldVo 模板配置字段VO
     * @return TemplateField
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateFieldVO enhanceResult(TemplateFieldVO templateFieldVo) {
        return templateFieldVo;
    }

    /**
     * 新增模板配置字段
     *
     * @param templateFieldSaveDto 模板配置字段新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TemplateFieldSaveDTO templateFieldSaveDto) {
        saveCheck(templateFieldSaveDto);
        // 字段必须挂在模板行上；编码是主体类型枚举，缺行时服务端按枚举补建默认行，保证写路径自洽
        Template template = templateSubjectDefaultsService.ensureTemplateByCode(templateFieldSaveDto.getTemplateCode());
        checkFieldCodeUnique(template.getTemplateId(), templateFieldSaveDto.getFieldCode(), null);
        TemplateField templateField = convertTemplateFieldSaveModel(templateFieldSaveDto);
        templateField.setTemplateId(template.getTemplateId());
        templateField.setDisplayName(defaultDisplayName(templateField.getDisplayName(), templateField.getFieldName()));
        return templateFieldRepository.save(templateField);
    }

    /**
     * 显示名称已从配置面收敛：不填时默认取字段名称，保持既有消费方（如交互表单标签）取值稳定。
     *
     * @param displayName 显示名称参数
     * @param fieldName   字段名称参数
     * @return 显示名称结果
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private String defaultDisplayName(String displayName, String fieldName) {
        return StringUtils.defaultIfBlank(displayName, fieldName);
    }

    /** 字段Code取值规则：字母开头，仅允许字母、数字、下划线；与库列长度一致 */
    private static final Pattern FIELD_CODE_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private static final int FIELD_CODE_MAX_LENGTH = 50;

    private static final int TEXT_MAX_LENGTH = 255;

    /** 数值型字段类型，默认值必须可解析为数字 */
    private static final Set<String> NUMERIC_FIELD_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("NUM", "MONEY", "FLOAT")));

    /** 允许的字段类型，与数据字典 fieldType 及扩展属性存储的 field_type 值域保持一致 */
    private static final Set<String> ALLOWED_FIELD_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("TXT", "NUM", "MONEY", "FLOAT", "DATE", "DATE_TIME", "JSON", "JSON_LIST")));

    /**
     * 保存检查
     *
     * <p>字段Code是扩展属性的存储键，必须满足标识符规则；数据类型、正则、默认值与
     * 四个取值开关在落库前统一校验，避免脏 schema 进入 EAV 存储侧。</p>
     *
     * @param templateFieldSaveDto 模板配置字段保存Dto
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void saveCheck(TemplateFieldSaveDTO templateFieldSaveDto) {
        checkFieldDefinition(templateFieldSaveDto.getFieldCode(),
                templateFieldSaveDto.getFieldName(), templateFieldSaveDto.getFieldType(),
                templateFieldSaveDto.getDefaultValue(), templateFieldSaveDto.getPatternRegexp(),
                templateFieldSaveDto.getIsVisible(), templateFieldSaveDto.getIsUnique(),
                templateFieldSaveDto.getAllowEdit(), templateFieldSaveDto.getAllowNull());
    }

    /**
     * 校验字段定义的公共规则。
     *
     * <p>显示名称不再单独收集（由字段名称派生），因此不参与校验。</p>
     *
     * @param fieldCode     字段Code参数
     * @param fieldName     字段名称参数
     * @param fieldType     数据类型参数
     * @param defaultValue  默认值参数
     * @param patternRegexp 正则表达式参数
     * @param isVisible     表单可见参数
     * @param isUnique      取值唯一参数
     * @param allowEdit     允许修改参数
     * @param allowNull     允许留空参数
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void checkFieldDefinition(String fieldCode, String fieldName,
                                      String fieldType, String defaultValue, String patternRegexp,
                                      Boolean isVisible, Boolean isUnique, Boolean allowEdit, Boolean allowNull) {
        ArgumentAssert.notBlank(fieldCode, "字段Code不能为空");
        ArgumentAssert.isTrue(fieldCode.length() <= FIELD_CODE_MAX_LENGTH,
                "字段Code长度不能超过" + FIELD_CODE_MAX_LENGTH + "个字符");
        ArgumentAssert.isTrue(FIELD_CODE_PATTERN.matcher(fieldCode).matches(),
                "字段Code仅允许字母开头，包含字母、数字、下划线");
        ArgumentAssert.notBlank(fieldName, "字段名称不能为空");
        ArgumentAssert.isTrue(fieldName.length() <= TEXT_MAX_LENGTH, "字段名称长度不能超过" + TEXT_MAX_LENGTH + "个字符");
        ArgumentAssert.notBlank(fieldType, "数据类型不能为空");
        ArgumentAssert.isTrue(ALLOWED_FIELD_TYPES.contains(fieldType),
                "不支持的数据类型「" + fieldType + "」，允许的类型：" + String.join("、", ALLOWED_FIELD_TYPES));
        ArgumentAssert.isTrue(defaultValue == null || defaultValue.length() <= TEXT_MAX_LENGTH,
                "默认值长度不能超过" + TEXT_MAX_LENGTH + "个字符");
        if (NUMERIC_FIELD_TYPES.contains(fieldType) && StringUtils.isNotBlank(defaultValue)) {
            ArgumentAssert.isTrue(defaultValue.matches("-?\\d+(\\.\\d+)?"),
                    "数据类型为「" + fieldType + "」时默认值必须是数字");
        }
        ArgumentAssert.isTrue(patternRegexp == null || patternRegexp.length() <= TEXT_MAX_LENGTH,
                "正则表达式长度不能超过" + TEXT_MAX_LENGTH + "个字符");
        if (StringUtils.isNotBlank(patternRegexp)) {
            try {
                Pattern.compile(patternRegexp);
            } catch (Exception e) {
                throw new IllegalArgumentException("正则表达式不合法：" + e.getMessage());
            }
        }
        ArgumentAssert.notNull(isVisible, "表单可见取值不能为空");
        ArgumentAssert.notNull(isUnique, "取值唯一取值不能为空");
        ArgumentAssert.notNull(allowEdit, "允许修改取值不能为空");
        ArgumentAssert.notNull(allowNull, "允许留空取值不能为空");
    }

    /**
     * 校验同一模板内字段Code唯一。
     *
     * @param templateId      模板id参数
     * @param fieldCode       字段Code参数
     * @param excludeFieldId  排除的字段id参数，更新时传自身id，新增传 null
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void checkFieldCodeUnique(String templateId, String fieldCode, Long excludeFieldId) {
        LambdaQueryWrapper<TemplateField> queryWrapper = new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, templateId)
                .eq(TemplateField::getFieldCode, fieldCode);
        if (excludeFieldId != null) {
            queryWrapper.ne(TemplateField::getId, excludeFieldId);
        }
        long exists = templateFieldRepository.count(queryWrapper);
        ArgumentAssert.isTrue(exists == 0, "字段Code「" + fieldCode + "」在该主体模板下已存在");
    }

    /**
     * 新增模型转换
     *
     * @param templateFieldSaveDto 模板配置字段保存Dto
     * @return TemplateField
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateField convertTemplateFieldSaveModel(TemplateFieldSaveDTO templateFieldSaveDto) {
        return TemplateFieldConvert.INSTANCE.convertTemplateField(templateFieldSaveDto);
    }

    /**
     * 修改模板配置字段
     *
     * @param templateFieldUpdateDto 模板配置字段修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TemplateFieldUpdateDTO templateFieldUpdateDto) {
        updateCheck(templateFieldUpdateDto);
        TemplateField existing = templateFieldRepository.getById(templateFieldUpdateDto.getId());
        TemplateField templateField = convertUpdateTemplateFieldModel(templateFieldUpdateDto);
        // 归属（模板行）与存储键不参与更新，避免已保存的属性数据失去字段定义
        templateField.setTemplateId(existing.getTemplateId());
        templateField.setTemplateCode(existing.getTemplateCode());
        templateField.setFieldCode(existing.getFieldCode());
        templateField.setDisplayName(defaultDisplayName(templateField.getDisplayName(), templateField.getFieldName()));
        LambdaUpdateWrapper<TemplateField> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(templateField, lambdaUpdateWrapper);
        return templateFieldRepository.update(templateField, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * <p>更新沿用新增的全部定义校验；归属模板与字段Code创建后不可修改，
     * 同模板内字段Code唯一性按排除自身校验。</p>
     *
     * @param templateFieldUpdateDto 模板配置字段更新对象
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void updateCheck(TemplateFieldUpdateDTO templateFieldUpdateDto) {
        ArgumentAssert.notNull(templateFieldUpdateDto.getId(), "ID不能为空");
        TemplateField existing = templateFieldRepository.getById(templateFieldUpdateDto.getId());
        ArgumentAssert.notNull(existing, "模板字段不存在或已被删除");
        String incomingCode = templateFieldUpdateDto.getTemplateCode();
        if (StringUtils.isNotBlank(incomingCode)) {
            ArgumentAssert.isTrue(existing.getTemplateCode().equalsIgnoreCase(incomingCode),
                    "字段归属的主体模板不允许修改");
        }
        if (StringUtils.isNotBlank(templateFieldUpdateDto.getFieldCode())) {
            ArgumentAssert.isTrue(existing.getFieldCode().equals(templateFieldUpdateDto.getFieldCode()),
                    "字段Code不允许修改");
        }
        checkFieldDefinition(existing.getFieldCode(),
                templateFieldUpdateDto.getFieldName(), templateFieldUpdateDto.getFieldType(),
                templateFieldUpdateDto.getDefaultValue(), templateFieldUpdateDto.getPatternRegexp(),
                templateFieldUpdateDto.getIsVisible(), templateFieldUpdateDto.getIsUnique(),
                templateFieldUpdateDto.getAllowEdit(), templateFieldUpdateDto.getAllowNull());
        checkFieldCodeUnique(existing.getTemplateId(), existing.getFieldCode(), existing.getId());
    }

    /**
     * 构建修改条件
     *
     * @param templateField 模板配置字段
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildUpdateWrapper(TemplateField templateField, LambdaUpdateWrapper<TemplateField> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TemplateField::getId, templateField.getId());
    }

    /**
     * 修改模型转换
     *
     * @param templateFieldUpdateDto 模板配置字段更新对象
     * @return TemplateField
     * @author zhouxinlei
     * @since 2023-04-18
     */
    public TemplateField convertUpdateTemplateFieldModel(TemplateFieldUpdateDTO templateFieldUpdateDto) {
        ArgumentAssert.notNull(templateFieldUpdateDto.getId(), "ID不能为空");
        return TemplateFieldConvert.INSTANCE.convertTemplateField(templateFieldUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return templateFieldRepository.removeById(id);
    }
}
