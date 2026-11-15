package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.TemplateConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TemplateService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 模板配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateServiceImpl implements TemplateService {

    private final TemplateRepository templateRepository;
    private final TemplateSubjectDefaultsService templateSubjectDefaultsService;

    /**
     * 分页条件查询
     *
     * @param templateDto 模板配置DTO对象
     * @param page 分页入参
     * @return Page<TemplateVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public Page<TemplateVO> page(Page<Template> page, TemplateDTO templateDto) {
        templateSubjectDefaultsService.ensureSubjectTemplates();
        queryPageCheck(templateDto);
        Template template = convertPageQueryTemplate(templateDto);
        QueryWrapper<Template> queryWrapper = new QueryWrapper<>(template);
        buildPageQueryWrapper(template, queryWrapper);
        Page<Template> templatePage = templateRepository.page(page, queryWrapper);
        return enhancePageResult(convertTemplateVoPage(templatePage));
    }

    /**
     * 分页条件检查
     *
     * @param templateDto 模板配置DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryPageCheck(TemplateDTO templateDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param templateDto 模板配置DTO对象
     * @return Template
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Template convertPageQueryTemplate(TemplateDTO templateDto) {
        return TemplateConvert.INSTANCE.convertTemplate(templateDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param template 模板配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildPageQueryWrapper(Template template, QueryWrapper<Template> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param templateVoPage 分页显示VO
     * @return Page<Template>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Page<TemplateVO> enhancePageResult(Page<TemplateVO> templateVoPage) {
        templateVoPage.getRecords().forEach(templateVO -> {
        });
        return templateVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Template>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Page<TemplateVO> convertTemplateVoPage(Page<Template> page) {
        return TemplateConvert.INSTANCE.convertTemplateVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param templateDto 模板配置DTO对象
     * @return List<TemplateVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public List<TemplateVO> list(TemplateDTO templateDto) {
        templateSubjectDefaultsService.ensureSubjectTemplates();
        queryListCheck(templateDto);
        Template template = convertTemplateListQuery(templateDto);
        QueryWrapper<Template> queryWrapper = new QueryWrapper<>(template);
        buildListQueryWrapper(template, queryWrapper);
        List<Template> templateList = templateRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TemplateVO> templateVoList = convertTemplateVoList(templateList);
        return enhanceListResult(templateVoList);
    }

    /**
     * 集合条件检查
     *
     * @param templateDto 模板配置DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryListCheck(TemplateDTO templateDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param templateDto 模板配置DTO对象
     * @return Page<Template>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Template convertTemplateListQuery(TemplateDTO templateDto) {
        return TemplateConvert.INSTANCE.convertTemplate(templateDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param template 模板配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildListQueryWrapper(Template template, QueryWrapper<Template> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param templateList 模板配置列表
     * @return List<TemplateVO>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    public List<TemplateVO> convertTemplateVoList(List<Template> templateList) {
        return TemplateConvert.INSTANCE.convertTemplateVoList(templateList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param templateVoList 模板配置VO列表
     * @return List<Template>
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private List<TemplateVO> enhanceListResult(List<TemplateVO> templateVoList) {
        templateVoList.forEach(templateVO -> {
        });
        return templateVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TemplateVO
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    public TemplateVO getById(Long id) {
        Template template = templateRepository.getById(id);
        TemplateVO templateVo = convertTemplateVo(template);
        return enhanceResult(templateVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param template 模板配置
     * @return TemplateVO
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateVO convertTemplateVo(Template template) {
        return TemplateConvert.INSTANCE.convertTemplateVo(template);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param templateVO 模板配置VO
     * @return Template
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private TemplateVO enhanceResult(TemplateVO templateVO) {
        return templateVO;
    }

    /**
     * 新增模板配置
     *
     * @param templateSaveDto 模板配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TemplateSaveDTO templateSaveDto) {
        saveCheck(templateSaveDto);
        Template template = convertTemplateSaveModel(templateSaveDto);
        template.setTemplateId(IdUtil.fastSimpleUUID());
        if (template.getSort() == null) {
            template.setSort(0);
        }
        if (template.getStatus() == null) {
            template.setStatus(Boolean.TRUE);
        }
        return templateRepository.save(template);
    }

    /**
     * 保存检查
     *
     * <p>模板编码是服务端封闭的主体类型枚举，不是可自由命名的资源标识；
     * 编码必须取值于 {@link AttributeSubjectType}，且租户内不允许重复。</p>
     *
     * @param templateSaveDto 模板配置保存Dto
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void saveCheck(TemplateSaveDTO templateSaveDto) {
        String templateCode = templateSaveDto.getTemplateCode();
        ArgumentAssert.notBlank(templateCode, "模板编码不能为空");
        AttributeSubjectType subjectType = AttributeSubjectType.fromCode(templateCode);
        ArgumentAssert.isTrue(subjectType != null,
                "不支持的模板编码「" + templateCode + "」，允许的主体类型：" + AttributeSubjectType.joinedCodes());
        long exists = templateRepository.count(new LambdaQueryWrapper<Template>()
                .eq(Template::getTemplateCode, subjectType.getCode()));
        ArgumentAssert.isTrue(exists == 0, "主体类型「" + subjectType.getName() + "」的模板已存在，不允许重复创建");
    }

    /**
     * 新增模型转换
     *
     * @param templateSaveDto 模板配置保存Dto
     * @return Template
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private Template convertTemplateSaveModel(TemplateSaveDTO templateSaveDto) {
        return TemplateConvert.INSTANCE.convertTemplate(templateSaveDto);
    }

    /**
     * 修改模板配置
     *
     * @param templateUpdateDto 模板配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-18
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TemplateUpdateDTO templateUpdateDto) {
        updateCheck(templateUpdateDto);
        Template template = convertUpdateTemplateModel(templateUpdateDto);
        // 编码是主体类型标识，落库后不再参与更新，避免属性存量数据失去归属
        template.setTemplateCode(null);
        LambdaUpdateWrapper<Template> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(template, lambdaUpdateWrapper);
        return templateRepository.update(template, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * <p>模板编码创建后不可修改；传入值与既有值不一致时直接拒绝，
     * 防止把模板行指到另一个主体类型上。</p>
     *
     * @param templateUpdateDto 模板配置更新对象
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void updateCheck(TemplateUpdateDTO templateUpdateDto) {
        ArgumentAssert.notNull(templateUpdateDto.getId(), "ID不能为空");
        Template existing = templateRepository.getById(templateUpdateDto.getId());
        ArgumentAssert.notNull(existing, "模板不存在或已被删除");
        String incomingCode = templateUpdateDto.getTemplateCode();
        if (StringUtils.isNotBlank(incomingCode)) {
            ArgumentAssert.isTrue(existing.getTemplateCode().equalsIgnoreCase(incomingCode),
                    "模板编码不允许修改");
        }
    }

    /**
     * 构建修改条件
     *
     * @param template 模板配置
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildUpdateWrapper(Template template, LambdaUpdateWrapper<Template> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Template::getId, template.getId());
    }

    /**
     * 修改模型转换
     *
     * @param templateUpdateDto 模板配置更新对象
     * @return Template
     * @author zhouxinlei
     * @since 2023-04-18
     */
    public Template convertUpdateTemplateModel(TemplateUpdateDTO templateUpdateDto) {
        ArgumentAssert.notNull(templateUpdateDto.getId(), "ID不能为空");
        return TemplateConvert.INSTANCE.convertTemplate(templateUpdateDto);
    }

    /**
     * 删除
     *
     * <p>主体类型模板是租户的固定配置行（每类主体一份字段 schema），不允许删除；
     * 需要下线时改用启用/禁用。历史遗留的非主体类型模板仍允许清理。</p>
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-10-24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        Template existing = templateRepository.getById(id);
        ArgumentAssert.notNull(existing, "模板不存在或已被删除");
        AttributeSubjectType subjectType = AttributeSubjectType.fromCode(existing.getTemplateCode());
        ArgumentAssert.isTrue(subjectType == null, "主体类型模板不允许删除，请改用禁用");
        return templateRepository.removeById(id);
    }
}
