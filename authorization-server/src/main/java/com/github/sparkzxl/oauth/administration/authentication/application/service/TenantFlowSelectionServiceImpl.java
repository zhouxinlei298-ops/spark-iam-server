package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.convert.TenantFlowSelectionConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowSelectionService;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户Flow选择状态 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantFlowSelectionServiceImpl implements TenantFlowSelectionService {

    private final TenantFlowSelectionRepository tenantFlowSelectionRepository;

    /**
     * 分页条件查询
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @param page 分页入参
     * @return Page<TenantFlowSelectionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public Page<TenantFlowSelectionVO> page(Page<TenantFlowSelection> page, TenantFlowSelectionDTO tenantFlowSelectionDto) {
        queryPageCheck(tenantFlowSelectionDto);
        TenantFlowSelection tenantFlowSelection = convertPageQueryTenantFlowSelection(tenantFlowSelectionDto);
        QueryWrapper<TenantFlowSelection> queryWrapper = new QueryWrapper<>(tenantFlowSelection);
        buildPageQueryWrapper(tenantFlowSelection, queryWrapper);
        Page<TenantFlowSelection> tenantFlowSelectionPage = tenantFlowSelectionRepository.page(page, queryWrapper);
        return assignment(convertTenantFlowSelectionVoPage(tenantFlowSelectionPage));
    }

    /**
     * 分页条件检查
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryPageCheck(TenantFlowSelectionDTO tenantFlowSelectionDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @return TenantFlowSelection
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowSelection convertPageQueryTenantFlowSelection(TenantFlowSelectionDTO tenantFlowSelectionDto) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelection(tenantFlowSelectionDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param tenantFlowSelection 租户Flow选择状态
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildPageQueryWrapper(TenantFlowSelection tenantFlowSelection, QueryWrapper<TenantFlowSelection> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param tenantFlowSelectionVoPage 分页显示VO
     * @return Page<TenantFlowSelection>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<TenantFlowSelectionVO> assignment(Page<TenantFlowSelectionVO> tenantFlowSelectionVoPage) {
        tenantFlowSelectionVoPage.getRecords().forEach(tenantFlowSelectionVo -> {
        });
        return tenantFlowSelectionVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<TenantFlowSelection>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<TenantFlowSelectionVO> convertTenantFlowSelectionVoPage(Page<TenantFlowSelection> page) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelectionVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @return List<TenantFlowSelectionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public List<TenantFlowSelectionVO> list(TenantFlowSelectionDTO tenantFlowSelectionDto) {
        queryListCheck(tenantFlowSelectionDto);
        TenantFlowSelection tenantFlowSelection = convertTenantFlowSelectionListQuery(tenantFlowSelectionDto);
        QueryWrapper<TenantFlowSelection> queryWrapper = new QueryWrapper<>(tenantFlowSelection);
        buildListQueryWrapper(tenantFlowSelection, queryWrapper);
        List<TenantFlowSelection> tenantFlowSelectionList = tenantFlowSelectionRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TenantFlowSelectionVO> tenantFlowSelectionVoList = convertTenantFlowSelectionVoList(tenantFlowSelectionList);
        return assignment(tenantFlowSelectionVoList);
    }

    /**
     * 集合条件检查
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryListCheck(TenantFlowSelectionDTO tenantFlowSelectionDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @return Page<TenantFlowSelection>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowSelection convertTenantFlowSelectionListQuery(TenantFlowSelectionDTO tenantFlowSelectionDto) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelection(tenantFlowSelectionDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param tenantFlowSelection 租户Flow选择状态
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildListQueryWrapper(TenantFlowSelection tenantFlowSelection, QueryWrapper<TenantFlowSelection> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param tenantFlowSelectionList 租户Flow选择状态列表
     * @return List<TenantFlowSelectionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public List<TenantFlowSelectionVO> convertTenantFlowSelectionVoList(List<TenantFlowSelection> tenantFlowSelectionList) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelectionVoList(tenantFlowSelectionList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param tenantFlowSelectionVoList 租户Flow选择状态VO列表
     * @return List<TenantFlowSelection>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private List<TenantFlowSelectionVO> assignment(List<TenantFlowSelectionVO> tenantFlowSelectionVoList) {
        tenantFlowSelectionVoList.forEach(tenantFlowSelectionVo -> {
        });
        return tenantFlowSelectionVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TenantFlowSelectionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public TenantFlowSelectionVO getById(Long id) {
        TenantFlowSelection tenantFlowSelection = tenantFlowSelectionRepository.getById(id);
        TenantFlowSelectionVO tenantFlowSelectionVo = convertTenantFlowSelectionVo(tenantFlowSelection);
        return assignment(tenantFlowSelectionVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param tenantFlowSelection 租户Flow选择状态
     * @return TenantFlowSelectionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowSelectionVO convertTenantFlowSelectionVo(TenantFlowSelection tenantFlowSelection) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelectionVo(tenantFlowSelection);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param tenantFlowSelectionVo 租户Flow选择状态VO
     * @return TenantFlowSelection
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowSelectionVO assignment(TenantFlowSelectionVO tenantFlowSelectionVo) {
        return tenantFlowSelectionVo;
    }

    /**
     * 新增租户Flow选择状态
     *
     * @param tenantFlowSelectionSaveDto 租户Flow选择状态新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TenantFlowSelectionSaveDTO tenantFlowSelectionSaveDto) {
        saveCheck(tenantFlowSelectionSaveDto);
        TenantFlowSelection tenantFlowSelection = convertTenantFlowSelectionSaveModel(tenantFlowSelectionSaveDto);
        return tenantFlowSelectionRepository.save(tenantFlowSelection);
    }

    /**
     * 保存检查
     *
     * @param tenantFlowSelectionSaveDto 租户Flow选择状态保存Dto
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void saveCheck(TenantFlowSelectionSaveDTO tenantFlowSelectionSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param tenantFlowSelectionSaveDto 租户Flow选择状态保存Dto
     * @return TenantFlowSelection
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private TenantFlowSelection convertTenantFlowSelectionSaveModel(TenantFlowSelectionSaveDTO tenantFlowSelectionSaveDto) {
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelection(tenantFlowSelectionSaveDto);
    }

    /**
     * 修改租户Flow选择状态
     *
     * @param tenantFlowSelectionUpdateDto 租户Flow选择状态修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantFlowSelectionUpdateDTO tenantFlowSelectionUpdateDto) {
        updateCheck(tenantFlowSelectionUpdateDto);
        TenantFlowSelection tenantFlowSelection = convertUpdateTenantFlowSelectionModel(tenantFlowSelectionUpdateDto);
        LambdaUpdateWrapper<TenantFlowSelection> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(tenantFlowSelection, lambdaUpdateWrapper);
        return tenantFlowSelectionRepository.update(tenantFlowSelection, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param tenantFlowSelectionUpdateDto 租户Flow选择状态更新对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void updateCheck(TenantFlowSelectionUpdateDTO tenantFlowSelectionUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param tenantFlowSelection 租户Flow选择状态
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildUpdateWrapper(TenantFlowSelection tenantFlowSelection, LambdaUpdateWrapper<TenantFlowSelection> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TenantFlowSelection::getId, tenantFlowSelection.getId());
    }

    /**
     * 修改模型转换
     *
     * @param tenantFlowSelectionUpdateDto 租户Flow选择状态更新对象
     * @return TenantFlowSelection
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public TenantFlowSelection convertUpdateTenantFlowSelectionModel(TenantFlowSelectionUpdateDTO tenantFlowSelectionUpdateDto) {
        ArgumentAssert.notNull(tenantFlowSelectionUpdateDto.getId(), "ID不能为空");
        return TenantFlowSelectionConvert.INSTANCE.convertTenantFlowSelection(tenantFlowSelectionUpdateDto);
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
        return tenantFlowSelectionRepository.removeById(id);
    }
}

