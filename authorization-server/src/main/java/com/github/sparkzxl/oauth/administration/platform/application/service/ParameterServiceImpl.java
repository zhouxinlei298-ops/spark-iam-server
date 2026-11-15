package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.convert.ParameterConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.ParameterService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.ParameterRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Parameter;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 系统参数 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParameterServiceImpl implements ParameterService {

    private final ParameterRepository parameterRepository;

    /**
     * 分页条件查询
     *
     * @param parameterDto 系统参数DTO对象
     * @param page 分页入参
     * @return Page<ParameterVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<ParameterVO> page(Page<Parameter> page, ParameterDTO parameterDto) {
        queryPageCheck(parameterDto);
        Parameter parameter = convertPageQueryParameter(parameterDto);
        QueryWrapper<Parameter> queryWrapper = new QueryWrapper<>(parameter);
        buildPageQueryWrapper(parameter, queryWrapper);
        Page<Parameter> parameterPage = parameterRepository.page(page, queryWrapper);
        return enhancePageResult(convertParameterVoPage(parameterPage));
    }

    /**
     * 分页条件检查
     *
     * @param parameterDto 系统参数DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(ParameterDTO parameterDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param parameterDto 系统参数DTO对象
     * @return Parameter
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Parameter convertPageQueryParameter(ParameterDTO parameterDto) {
        return ParameterConvert.INSTANCE.convertParameter(parameterDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param parameter 系统参数
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Parameter parameter, QueryWrapper<Parameter> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param parameterVoPage 分页显示VO
     * @return Page<Parameter>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<ParameterVO> enhancePageResult(Page<ParameterVO> parameterVoPage) {
        parameterVoPage.getRecords().forEach(parameterVO -> {
        });
        return parameterVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Parameter>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<ParameterVO> convertParameterVoPage(Page<Parameter> page) {
        return ParameterConvert.INSTANCE.convertParameterVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param parameterDto 系统参数DTO对象
     * @return List<ParameterVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<ParameterVO> list(ParameterDTO parameterDto) {
        queryListCheck(parameterDto);
        Parameter parameter = convertParameterListQuery(parameterDto);
        QueryWrapper<Parameter> queryWrapper = new QueryWrapper<>(parameter);
        buildListQueryWrapper(parameter, queryWrapper);
        List<Parameter> parameterList = parameterRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ParameterVO> parameterVOList = convertParameterVoList(parameterList);
        return enhanceListResult(parameterVOList);
    }

    /**
     * 集合条件检查
     *
     * @param parameterDto 系统参数DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(ParameterDTO parameterDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param parameterDto 系统参数DTO对象
     * @return Page<Parameter>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Parameter convertParameterListQuery(ParameterDTO parameterDto) {
        return ParameterConvert.INSTANCE.convertParameter(parameterDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param parameter 系统参数
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Parameter parameter, QueryWrapper<Parameter> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param parameterList 系统参数列表
     * @return List<ParameterVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<ParameterVO> convertParameterVoList(List<Parameter> parameterList) {
        return ParameterConvert.INSTANCE.convertParameterVoList(parameterList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param parameterVOList 系统参数VO列表
     * @return List<Parameter>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<ParameterVO> enhanceListResult(List<ParameterVO> parameterVOList) {
        parameterVOList.forEach(parameterVO -> {
        });
        return parameterVOList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ParameterVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public ParameterVO getById(Long id) {
        Parameter parameter = parameterRepository.getById(id);
        ParameterVO parameterVO = convertParameterVo(parameter);
        return enhanceResult(parameterVO);
    }

    /**
     * 详情显示模型转换
     *
     * @param parameter 系统参数
     * @return ParameterVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private ParameterVO convertParameterVo(Parameter parameter) {
        return ParameterConvert.INSTANCE.convertParameterVo(parameter);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param parameterVO 系统参数VO
     * @return Parameter
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private ParameterVO enhanceResult(ParameterVO parameterVO) {
        return parameterVO;
    }

    /**
     * 新增系统参数
     *
     * @param parameterSaveDto 系统参数新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ParameterSaveDTO parameterSaveDto) {
        saveCheck(parameterSaveDto);
        Parameter parameter = convertParameterSaveModel(parameterSaveDto);
        return parameterRepository.save(parameter);
    }

    /**
     * 保存检查
     *
     * @param parameterSaveDto 系统参数保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(ParameterSaveDTO parameterSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param parameterSaveDto 系统参数保存Dto
     * @return Parameter
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Parameter convertParameterSaveModel(ParameterSaveDTO parameterSaveDto) {
        return ParameterConvert.INSTANCE.convertParameter(parameterSaveDto);
    }

    /**
     * 修改系统参数
     *
     * @param parameterUpdateDto 系统参数修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ParameterUpdateDTO parameterUpdateDto) {
        updateCheck(parameterUpdateDto);
        Parameter parameter = convertUpdateParameterModel(parameterUpdateDto);
        LambdaUpdateWrapper<Parameter> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(parameter, lambdaUpdateWrapper);
        return parameterRepository.update(parameter, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param parameterUpdateDto 系统参数更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(ParameterUpdateDTO parameterUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param parameter 系统参数
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Parameter parameter, LambdaUpdateWrapper<Parameter> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Parameter::getId, parameter.getId());
    }

    /**
     * 修改模型转换
     *
     * @param parameterUpdateDto 系统参数更新对象
     * @return Parameter
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Parameter convertUpdateParameterModel(ParameterUpdateDTO parameterUpdateDto) {
        ArgumentAssert.notNull(parameterUpdateDto.getId(), "ID不能为空");
        return ParameterConvert.INSTANCE.convertParameter(parameterUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return parameterRepository.removeById(id);
    }

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteBatchByIds(DeleteDTO<Long> deleteDto) {
        ArgumentAssert.notNull(deleteDto.getIds(), "id集合不能为空");
        return parameterRepository.removeBatchByIds(deleteDto.getIds());
    }
}
