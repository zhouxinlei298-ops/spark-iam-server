package org.apollo.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apollo.oauth.administration.authentication.application.convert.TenantAuthPageAssetConvert;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetSaveDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetUpdateDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetVO;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPageAssetService;
import org.apollo.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户认证页受控资产 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantAuthPageAssetServiceImpl implements TenantAuthPageAssetService {

    private final TenantAuthPageAssetRepository tenantAuthPageAssetRepository;

    /**
     * 分页条件查询
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @param page:                   分页入参
     * @return Page<TenantAuthPageAssetVO>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    public Page<TenantAuthPageAssetVO> page(Page<TenantAuthPageAsset> page, TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        queryPageCheck(tenantAuthPageAssetDto);
        TenantAuthPageAsset tenantAuthPageAsset = convertPageQueryTenantAuthPageAsset(tenantAuthPageAssetDto);
        QueryWrapper<TenantAuthPageAsset> queryWrapper = new QueryWrapper<>(tenantAuthPageAsset);
        buildPageQueryWrapper(tenantAuthPageAsset, queryWrapper);
        Page<TenantAuthPageAsset> tenantAuthPageAssetPage = tenantAuthPageAssetRepository.page(page, queryWrapper);
        return assignment(convertTenantAuthPageAssetVoPage(tenantAuthPageAssetPage));
    }

    /**
     * 分页条件检查
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void queryPageCheck(TenantAuthPageAssetDTO tenantAuthPageAssetDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @return TenantAuthPageAsset
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private TenantAuthPageAsset convertPageQueryTenantAuthPageAsset(TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAsset(tenantAuthPageAssetDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param tenantAuthPageAsset: 租户认证页受控资产
     * @param queryWrapper:        查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void buildPageQueryWrapper(TenantAuthPageAsset tenantAuthPageAsset, QueryWrapper<TenantAuthPageAsset> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param tenantAuthPageAssetVoPage: 分页显示VO
     * @return Page<TenantAuthPageAsset>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private Page<TenantAuthPageAssetVO> assignment(Page<TenantAuthPageAssetVO> tenantAuthPageAssetVoPage) {
        tenantAuthPageAssetVoPage.getRecords().forEach(tenantAuthPageAssetVo -> {
        });
        return tenantAuthPageAssetVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<TenantAuthPageAsset>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private Page<TenantAuthPageAssetVO> convertTenantAuthPageAssetVoPage(Page<TenantAuthPageAsset> page) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAssetVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @return List<TenantAuthPageAssetVO>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    public List<TenantAuthPageAssetVO> list(TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        queryListCheck(tenantAuthPageAssetDto);
        TenantAuthPageAsset tenantAuthPageAsset = convertTenantAuthPageAssetListQuery(tenantAuthPageAssetDto);
        QueryWrapper<TenantAuthPageAsset> queryWrapper = new QueryWrapper<>(tenantAuthPageAsset);
        buildListQueryWrapper(tenantAuthPageAsset, queryWrapper);
        List<TenantAuthPageAsset> tenantAuthPageAssetList = tenantAuthPageAssetRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TenantAuthPageAssetVO> tenantAuthPageAssetVoList = convertTenantAuthPageAssetVoList(tenantAuthPageAssetList);
        return assignment(tenantAuthPageAssetVoList);
    }

    /**
     * 集合条件检查
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void queryListCheck(TenantAuthPageAssetDTO tenantAuthPageAssetDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO对象
     * @return Page<TenantAuthPageAsset>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private TenantAuthPageAsset convertTenantAuthPageAssetListQuery(TenantAuthPageAssetDTO tenantAuthPageAssetDto) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAsset(tenantAuthPageAssetDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param tenantAuthPageAsset: 租户认证页受控资产
     * @param queryWrapper:        查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void buildListQueryWrapper(TenantAuthPageAsset tenantAuthPageAsset, QueryWrapper<TenantAuthPageAsset> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param tenantAuthPageAssetList: 租户认证页受控资产列表
     * @return List<TenantAuthPageAssetVO>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    public List<TenantAuthPageAssetVO> convertTenantAuthPageAssetVoList(List<TenantAuthPageAsset> tenantAuthPageAssetList) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAssetVoList(tenantAuthPageAssetList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param tenantAuthPageAssetVoList: 租户认证页受控资产VO列表
     * @return List<TenantAuthPageAsset>
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private List<TenantAuthPageAssetVO> assignment(List<TenantAuthPageAssetVO> tenantAuthPageAssetVoList) {
        tenantAuthPageAssetVoList.forEach(tenantAuthPageAssetVo -> {
        });
        return tenantAuthPageAssetVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return TenantAuthPageAssetVO
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    public TenantAuthPageAssetVO getById(Long id) {
        TenantAuthPageAsset tenantAuthPageAsset = tenantAuthPageAssetRepository.getById(id);
        TenantAuthPageAssetVO tenantAuthPageAssetVo = convertTenantAuthPageAssetVo(tenantAuthPageAsset);
        return assignment(tenantAuthPageAssetVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param tenantAuthPageAsset: 租户认证页受控资产
     * @return TenantAuthPageAssetVO
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private TenantAuthPageAssetVO convertTenantAuthPageAssetVo(TenantAuthPageAsset tenantAuthPageAsset) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAssetVo(tenantAuthPageAsset);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param tenantAuthPageAssetVo: 租户认证页受控资产VO
     * @return TenantAuthPageAsset
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private TenantAuthPageAssetVO assignment(TenantAuthPageAssetVO tenantAuthPageAssetVo) {
        return tenantAuthPageAssetVo;
    }

    /**
     * 新增租户认证页受控资产
     *
     * @param tenantAuthPageAssetSaveDto 租户认证页受控资产新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto) {
        saveCheck(tenantAuthPageAssetSaveDto);
        TenantAuthPageAsset tenantAuthPageAsset = convertTenantAuthPageAssetSaveModel(tenantAuthPageAssetSaveDto);
        return tenantAuthPageAssetRepository.save(tenantAuthPageAsset);
    }

    /**
     * 保存检查
     *
     * @param tenantAuthPageAssetSaveDto: 租户认证页受控资产保存Dto
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void saveCheck(TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param tenantAuthPageAssetSaveDto: 租户认证页受控资产保存Dto
     * @return TenantAuthPageAsset
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private TenantAuthPageAsset convertTenantAuthPageAssetSaveModel(TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto) {
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAsset(tenantAuthPageAssetSaveDto);
    }

    /**
     * 修改租户认证页受控资产
     *
     * @param tenantAuthPageAssetUpdateDto 租户认证页受控资产修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto) {
        updateCheck(tenantAuthPageAssetUpdateDto);
        TenantAuthPageAsset tenantAuthPageAsset = convertUpdateTenantAuthPageAssetModel(tenantAuthPageAssetUpdateDto);
        LambdaUpdateWrapper<TenantAuthPageAsset> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(tenantAuthPageAsset, lambdaUpdateWrapper);
        return tenantAuthPageAssetRepository.update(tenantAuthPageAsset, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param tenantAuthPageAssetUpdateDto: 租户认证页受控资产更新对象
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void updateCheck(TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param tenantAuthPageAsset: 租户认证页受控资产
     * @param updateWrapper:       更新Wrapper
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    private void buildUpdateWrapper(TenantAuthPageAsset tenantAuthPageAsset, LambdaUpdateWrapper<TenantAuthPageAsset> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TenantAuthPageAsset::getId, tenantAuthPageAsset.getId());
    }

    /**
     * 修改模型转换
     *
     * @param tenantAuthPageAssetUpdateDto: 租户认证页受控资产更新对象
     * @return TenantAuthPageAsset
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    public TenantAuthPageAsset convertUpdateTenantAuthPageAssetModel(TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto) {
        ArgumentAssert.notNull(tenantAuthPageAssetUpdateDto.getId(), "ID不能为空");
        return TenantAuthPageAssetConvert.INSTANCE.convertTenantAuthPageAsset(tenantAuthPageAssetUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-30 19:47:47
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return tenantAuthPageAssetRepository.removeById(id);
    }
}

