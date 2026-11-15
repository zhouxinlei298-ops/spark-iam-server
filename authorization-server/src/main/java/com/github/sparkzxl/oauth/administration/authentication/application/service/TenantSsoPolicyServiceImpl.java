package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoProperties;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.convert.TenantSsoPolicyConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantSsoPolicyService;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantSsoPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.sso.SsoPolicyCacheInvalidator;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户SSO策略 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantSsoPolicyServiceImpl implements TenantSsoPolicyService {

    private final TenantSsoPolicyRepository tenantSsoPolicyRepository;
    private final IamSsoProperties iamSsoProperties;
    private final ApolloDeploymentProperties deploymentProperties;
    private final ObjectProvider<SsoPolicyCacheInvalidator> ssoPolicyCacheInvalidatorProvider;

    /**
     * 分页条件查询
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @param page 分页入参
     * @return Page<TenantSsoPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public Page<TenantSsoPolicyVO> page(Page<TenantSsoPolicy> page, TenantSsoPolicyDTO tenantSsoPolicyDto) {
        queryPageCheck(tenantSsoPolicyDto);
        TenantSsoPolicy tenantSsoPolicy = convertPageQueryTenantSsoPolicy(tenantSsoPolicyDto);
        QueryWrapper<TenantSsoPolicy> queryWrapper = new QueryWrapper<>(tenantSsoPolicy);
        buildPageQueryWrapper(tenantSsoPolicy, queryWrapper);
        Page<TenantSsoPolicy> tenantSsoPolicyPage = tenantSsoPolicyRepository.page(page, queryWrapper);
        return assignment(convertTenantSsoPolicyVoPage(tenantSsoPolicyPage));
    }

    /**
     * 分页条件检查
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void queryPageCheck(TenantSsoPolicyDTO tenantSsoPolicyDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @return TenantSsoPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private TenantSsoPolicy convertPageQueryTenantSsoPolicy(TenantSsoPolicyDTO tenantSsoPolicyDto) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicy(tenantSsoPolicyDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param tenantSsoPolicy 租户SSO策略
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildPageQueryWrapper(TenantSsoPolicy tenantSsoPolicy, QueryWrapper<TenantSsoPolicy> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param tenantSsoPolicyVoPage 分页显示VO
     * @return Page<TenantSsoPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private Page<TenantSsoPolicyVO> assignment(Page<TenantSsoPolicyVO> tenantSsoPolicyVoPage) {
        tenantSsoPolicyVoPage.getRecords().forEach(tenantSsoPolicyVo -> {
        });
        return tenantSsoPolicyVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<TenantSsoPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private Page<TenantSsoPolicyVO> convertTenantSsoPolicyVoPage(Page<TenantSsoPolicy> page) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicyVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @return List<TenantSsoPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public List<TenantSsoPolicyVO> list(TenantSsoPolicyDTO tenantSsoPolicyDto) {
        queryListCheck(tenantSsoPolicyDto);
        TenantSsoPolicy tenantSsoPolicy = convertTenantSsoPolicyListQuery(tenantSsoPolicyDto);
        QueryWrapper<TenantSsoPolicy> queryWrapper = new QueryWrapper<>(tenantSsoPolicy);
        buildListQueryWrapper(tenantSsoPolicy, queryWrapper);
        List<TenantSsoPolicy> tenantSsoPolicyList = tenantSsoPolicyRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TenantSsoPolicyVO> tenantSsoPolicyVoList = convertTenantSsoPolicyVoList(tenantSsoPolicyList);
        return assignment(tenantSsoPolicyVoList);
    }

    /**
     * 集合条件检查
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void queryListCheck(TenantSsoPolicyDTO tenantSsoPolicyDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @return Page<TenantSsoPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private TenantSsoPolicy convertTenantSsoPolicyListQuery(TenantSsoPolicyDTO tenantSsoPolicyDto) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicy(tenantSsoPolicyDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param tenantSsoPolicy 租户SSO策略
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildListQueryWrapper(TenantSsoPolicy tenantSsoPolicy, QueryWrapper<TenantSsoPolicy> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param tenantSsoPolicyList 租户SSO策略列表
     * @return List<TenantSsoPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    public List<TenantSsoPolicyVO> convertTenantSsoPolicyVoList(List<TenantSsoPolicy> tenantSsoPolicyList) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicyVoList(tenantSsoPolicyList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param tenantSsoPolicyVoList 租户SSO策略VO列表
     * @return List<TenantSsoPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private List<TenantSsoPolicyVO> assignment(List<TenantSsoPolicyVO> tenantSsoPolicyVoList) {
        tenantSsoPolicyVoList.forEach(tenantSsoPolicyVo -> {
        });
        return tenantSsoPolicyVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TenantSsoPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public TenantSsoPolicyVO getById(Long id) {
        TenantSsoPolicy tenantSsoPolicy = tenantSsoPolicyRepository.getById(id);
        TenantSsoPolicyVO tenantSsoPolicyVo = convertTenantSsoPolicyVo(tenantSsoPolicy);
        return assignment(tenantSsoPolicyVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param tenantSsoPolicy 租户SSO策略
     * @return TenantSsoPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private TenantSsoPolicyVO convertTenantSsoPolicyVo(TenantSsoPolicy tenantSsoPolicy) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicyVo(tenantSsoPolicy);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param tenantSsoPolicyVo 租户SSO策略VO
     * @return TenantSsoPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private TenantSsoPolicyVO assignment(TenantSsoPolicyVO tenantSsoPolicyVo) {
        return tenantSsoPolicyVo;
    }

    /**
     * 新增租户SSO策略
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TenantSsoPolicySaveDTO tenantSsoPolicySaveDto) {
        saveCheck(tenantSsoPolicySaveDto);
        TenantSsoPolicy tenantSsoPolicy = convertTenantSsoPolicySaveModel(tenantSsoPolicySaveDto);
        boolean saved = tenantSsoPolicyRepository.save(tenantSsoPolicy);
        if (saved) {
            evictSsoPolicyCache();
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void saveCheck(TenantSsoPolicySaveDTO tenantSsoPolicySaveDto) {

        validateTenantSsoPolicyLimits(tenantSsoPolicySaveDto.getIdleTimeoutSeconds(),
                tenantSsoPolicySaveDto.getMaxLifetimeSeconds());
    }

    /**
     * 新增模型转换
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略保存Dto
     * @return TenantSsoPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private TenantSsoPolicy convertTenantSsoPolicySaveModel(TenantSsoPolicySaveDTO tenantSsoPolicySaveDto) {
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicy(tenantSsoPolicySaveDto);
    }

    /**
     * 修改租户SSO策略
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto) {
        updateCheck(tenantSsoPolicyUpdateDto);
        TenantSsoPolicy tenantSsoPolicy = convertUpdateTenantSsoPolicyModel(tenantSsoPolicyUpdateDto);
        LambdaUpdateWrapper<TenantSsoPolicy> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(tenantSsoPolicy, lambdaUpdateWrapper);
        boolean updated = tenantSsoPolicyRepository.update(tenantSsoPolicy, lambdaUpdateWrapper);
        if (updated) {
            evictSsoPolicyCache();
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void updateCheck(TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto) {

        validateTenantSsoPolicyLimits(tenantSsoPolicyUpdateDto.getIdleTimeoutSeconds(),
                tenantSsoPolicyUpdateDto.getMaxLifetimeSeconds());
    }

    /**
     * 构建修改条件
     *
     * @param tenantSsoPolicy 租户SSO策略
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildUpdateWrapper(TenantSsoPolicy tenantSsoPolicy, LambdaUpdateWrapper<TenantSsoPolicy> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TenantSsoPolicy::getId, tenantSsoPolicy.getId());
    }

    /**
     * 校验租户 SSO 策略不得突破部署级 Nacos 硬上限。
     *
     * <p>保存时即拒绝越界值，避免依赖运行时 clamp 兜底静默修正；运行时解析器仍会二次 clamp。</p>
     */
    private void validateTenantSsoPolicyLimits(Integer idleTimeoutSeconds, Integer maxLifetimeSeconds) {
        ApolloDeploymentProperties.HardLimits limits = deploymentProperties.getSso().getHardLimits();
        long minIdle = Math.max(1L, limits.getMinIdleTimeout().getSeconds());
        long maxIdle = limits.getMaxIdleTimeoutCeiling().getSeconds();
        long maxLifetime = limits.getMaxLifetimeCeiling().getSeconds();
        if (idleTimeoutSeconds != null) {
            ArgumentAssert.isTrue(idleTimeoutSeconds >= minIdle,
                    "空闲超时不得低于部署最小值 " + minIdle + " 秒");
            ArgumentAssert.isTrue(idleTimeoutSeconds <= maxIdle,
                    "空闲超时不得突破部署硬上限 " + maxIdle + " 秒");
        }
        if (maxLifetimeSeconds != null) {
            ArgumentAssert.isTrue(maxLifetimeSeconds <= maxLifetime,
                    "最大生命周期不得突破部署硬上限 " + maxLifetime + " 秒");
        }
        if (idleTimeoutSeconds != null && maxLifetimeSeconds != null) {
            ArgumentAssert.isTrue(idleTimeoutSeconds <= maxLifetimeSeconds,
                    "空闲超时不得大于最大生命周期");
        }
    }

    /**
     * 修改模型转换
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略更新对象
     * @return TenantSsoPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    public TenantSsoPolicy convertUpdateTenantSsoPolicyModel(TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto) {
        ArgumentAssert.notNull(tenantSsoPolicyUpdateDto.getId(), "ID不能为空");
        return TenantSsoPolicyConvert.INSTANCE.convertTenantSsoPolicy(tenantSsoPolicyUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        boolean removed = tenantSsoPolicyRepository.removeById(id);
        if (removed) {
            evictSsoPolicyCache();
        }
        return removed;
    }

    /**
     * 策略变更后主动失效运行时缓存，使新策略立即生效而非等待 TTL 过期。
     *
     * <p>管理操作极低频，全量清除开销可忽略；通过 ObjectProvider 确保 SSO 未启用时不报错。</p>
     */
    private void evictSsoPolicyCache() {
        SsoPolicyCacheInvalidator invalidator = ssoPolicyCacheInvalidatorProvider.getIfAvailable();
        if (invalidator != null) {
            invalidator.evictAll();
        }
    }
}
