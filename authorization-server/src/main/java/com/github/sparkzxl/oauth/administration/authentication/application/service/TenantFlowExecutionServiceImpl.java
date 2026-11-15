package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.convert.TenantFlowExecutionConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowExecutionService;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户Flow执行步骤 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantFlowExecutionServiceImpl implements TenantFlowExecutionService {

    private final TenantFlowExecutionRepository tenantFlowExecutionRepository;

    /**
     * 分页条件查询
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @param page 分页入参
     * @return Page<TenantFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public Page<TenantFlowExecutionVO> page(Page<TenantFlowExecution> page, TenantFlowExecutionDTO tenantFlowExecutionDto) {
        queryPageCheck(tenantFlowExecutionDto);
        TenantFlowExecution tenantFlowExecution = convertPageQueryTenantFlowExecution(tenantFlowExecutionDto);
        QueryWrapper<TenantFlowExecution> queryWrapper = new QueryWrapper<>(tenantFlowExecution);
        buildPageQueryWrapper(tenantFlowExecution, queryWrapper);
        Page<TenantFlowExecution> tenantFlowExecutionPage = tenantFlowExecutionRepository.page(page, queryWrapper);
        return assignment(convertTenantFlowExecutionVoPage(tenantFlowExecutionPage));
    }

    /**
     * 分页条件检查
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryPageCheck(TenantFlowExecutionDTO tenantFlowExecutionDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @return TenantFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowExecution convertPageQueryTenantFlowExecution(TenantFlowExecutionDTO tenantFlowExecutionDto) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecution(tenantFlowExecutionDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param tenantFlowExecution 租户Flow执行步骤
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildPageQueryWrapper(TenantFlowExecution tenantFlowExecution, QueryWrapper<TenantFlowExecution> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param tenantFlowExecutionVoPage 分页显示VO
     * @return Page<TenantFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<TenantFlowExecutionVO> assignment(Page<TenantFlowExecutionVO> tenantFlowExecutionVoPage) {
        tenantFlowExecutionVoPage.getRecords().forEach(tenantFlowExecutionVo -> {
        });
        return tenantFlowExecutionVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<TenantFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<TenantFlowExecutionVO> convertTenantFlowExecutionVoPage(Page<TenantFlowExecution> page) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecutionVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @return List<TenantFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public List<TenantFlowExecutionVO> list(TenantFlowExecutionDTO tenantFlowExecutionDto) {
        queryListCheck(tenantFlowExecutionDto);
        TenantFlowExecution tenantFlowExecution = convertTenantFlowExecutionListQuery(tenantFlowExecutionDto);
        QueryWrapper<TenantFlowExecution> queryWrapper = new QueryWrapper<>(tenantFlowExecution);
        buildListQueryWrapper(tenantFlowExecution, queryWrapper);
        List<TenantFlowExecution> tenantFlowExecutionList = tenantFlowExecutionRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TenantFlowExecutionVO> tenantFlowExecutionVoList = convertTenantFlowExecutionVoList(tenantFlowExecutionList);
        return assignment(tenantFlowExecutionVoList);
    }

    /**
     * 集合条件检查
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryListCheck(TenantFlowExecutionDTO tenantFlowExecutionDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @return Page<TenantFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowExecution convertTenantFlowExecutionListQuery(TenantFlowExecutionDTO tenantFlowExecutionDto) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecution(tenantFlowExecutionDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param tenantFlowExecution 租户Flow执行步骤
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildListQueryWrapper(TenantFlowExecution tenantFlowExecution, QueryWrapper<TenantFlowExecution> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param tenantFlowExecutionList 租户Flow执行步骤列表
     * @return List<TenantFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public List<TenantFlowExecutionVO> convertTenantFlowExecutionVoList(List<TenantFlowExecution> tenantFlowExecutionList) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecutionVoList(tenantFlowExecutionList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param tenantFlowExecutionVoList 租户Flow执行步骤VO列表
     * @return List<TenantFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private List<TenantFlowExecutionVO> assignment(List<TenantFlowExecutionVO> tenantFlowExecutionVoList) {
        tenantFlowExecutionVoList.forEach(tenantFlowExecutionVo -> {
        });
        return tenantFlowExecutionVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TenantFlowExecutionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public TenantFlowExecutionVO getById(Long id) {
        TenantFlowExecution tenantFlowExecution = tenantFlowExecutionRepository.getById(id);
        TenantFlowExecutionVO tenantFlowExecutionVo = convertTenantFlowExecutionVo(tenantFlowExecution);
        return assignment(tenantFlowExecutionVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param tenantFlowExecution 租户Flow执行步骤
     * @return TenantFlowExecutionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowExecutionVO convertTenantFlowExecutionVo(TenantFlowExecution tenantFlowExecution) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecutionVo(tenantFlowExecution);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param tenantFlowExecutionVo 租户Flow执行步骤VO
     * @return TenantFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowExecutionVO assignment(TenantFlowExecutionVO tenantFlowExecutionVo) {
        return tenantFlowExecutionVo;
    }

    /**
     * 新增租户Flow执行步骤
     *
     * @param tenantFlowExecutionSaveDto 租户Flow执行步骤新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TenantFlowExecutionSaveDTO tenantFlowExecutionSaveDto) {
        saveCheck(tenantFlowExecutionSaveDto);
        TenantFlowExecution tenantFlowExecution = convertTenantFlowExecutionSaveModel(tenantFlowExecutionSaveDto);
        return tenantFlowExecutionRepository.save(tenantFlowExecution);
    }

    /**
     * 保存检查
     *
     * @param tenantFlowExecutionSaveDto 租户Flow执行步骤保存Dto
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void saveCheck(TenantFlowExecutionSaveDTO tenantFlowExecutionSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param tenantFlowExecutionSaveDto 租户Flow执行步骤保存Dto
     * @return TenantFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowExecution convertTenantFlowExecutionSaveModel(TenantFlowExecutionSaveDTO tenantFlowExecutionSaveDto) {
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecution(tenantFlowExecutionSaveDto);
    }

    /**
     * 修改租户Flow执行步骤
     *
     * @param tenantFlowExecutionUpdateDto 租户Flow执行步骤修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantFlowExecutionUpdateDTO tenantFlowExecutionUpdateDto) {
        updateCheck(tenantFlowExecutionUpdateDto);
        TenantFlowExecution tenantFlowExecution = convertUpdateTenantFlowExecutionModel(tenantFlowExecutionUpdateDto);
        LambdaUpdateWrapper<TenantFlowExecution> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(tenantFlowExecution, lambdaUpdateWrapper);
        return tenantFlowExecutionRepository.update(tenantFlowExecution, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param tenantFlowExecutionUpdateDto 租户Flow执行步骤更新对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void updateCheck(TenantFlowExecutionUpdateDTO tenantFlowExecutionUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param tenantFlowExecution 租户Flow执行步骤
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildUpdateWrapper(TenantFlowExecution tenantFlowExecution, LambdaUpdateWrapper<TenantFlowExecution> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TenantFlowExecution::getId, tenantFlowExecution.getId());
    }

    /**
     * 修改模型转换
     *
     * @param tenantFlowExecutionUpdateDto 租户Flow执行步骤更新对象
     * @return TenantFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public TenantFlowExecution convertUpdateTenantFlowExecutionModel(TenantFlowExecutionUpdateDTO tenantFlowExecutionUpdateDto) {
        ArgumentAssert.notNull(tenantFlowExecutionUpdateDto.getId(), "ID不能为空");
        return TenantFlowExecutionConvert.INSTANCE.convertTenantFlowExecution(tenantFlowExecutionUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return tenantFlowExecutionRepository.removeById(id);
    }
}

