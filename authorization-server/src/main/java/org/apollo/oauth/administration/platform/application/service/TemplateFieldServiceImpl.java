package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.application.convert.TemplateFieldConvert;
import org.apollo.oauth.administration.platform.application.model.TemplateFieldDTO;
import org.apollo.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import org.apollo.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.TemplateFieldVO;
import org.apollo.oauth.administration.platform.application.service.TemplateFieldService;
import org.apollo.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.TemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.Template;
import org.apollo.oauth.administration.platform.infrastructure.entity.TemplateField;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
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

    /**
     * 分页条件查询
     *
     * @param templateFieldDto: 模板配置字段DTO对象
     * @param page:             分页入参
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
     * @param templateFieldDto: 模板配置字段DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryPageCheck(TemplateFieldDTO templateFieldDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param templateFieldDto: 模板配置字段DTO对象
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
     * @param templateField: 模板配置字段
     * @param queryWrapper:  查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildPageQueryWrapper(TemplateField templateField, QueryWrapper<TemplateField> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param templateFieldVoPage: 分页显示VO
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
     * @param page: 分页显示VO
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
     * @param templateFieldDto: 模板配置字段DTO对象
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
     * @param templateFieldDto: 模板配置字段DTO对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void queryListCheck(TemplateFieldDTO templateFieldDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param templateFieldDto: 模板配置字段DTO对象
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
     * @param templateField: 模板配置字段
     * @param queryWrapper:  查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void buildListQueryWrapper(TemplateField templateField, QueryWrapper<TemplateField> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param templateFieldList: 模板配置字段列表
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
     * @param templateFieldVoList: 模板配置字段VO列表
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
     * @param id: id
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
     * @param templateField: 模板配置字段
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
     * @param templateFieldVo: 模板配置字段VO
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
        String templateCode = templateFieldSaveDto.getTemplateCode();
        Template template = templateRepository.getByTemplateCode(templateCode);
        TemplateField templateField = convertTemplateFieldSaveModel(templateFieldSaveDto);
        templateField.setTemplateId(template.getTemplateId());
        return templateFieldRepository.save(templateField);
    }

    /**
     * 保存检查
     *
     * @param templateFieldSaveDto: 模板配置字段保存Dto
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void saveCheck(TemplateFieldSaveDTO templateFieldSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param templateFieldSaveDto: 模板配置字段保存Dto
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
        TemplateField templateField = convertUpdateTemplateFieldModel(templateFieldUpdateDto);
        LambdaUpdateWrapper<TemplateField> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(templateField, lambdaUpdateWrapper);
        return templateFieldRepository.update(templateField, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param templateFieldUpdateDto: 模板配置字段更新对象
     * @author zhouxinlei
     * @since 2023-04-18
     */
    private void updateCheck(TemplateFieldUpdateDTO templateFieldUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param templateField: 模板配置字段
     * @param updateWrapper: 更新Wrapper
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
     * @param templateFieldUpdateDto: 模板配置字段更新对象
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
     * @param id: id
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
