package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apollo.oauth.administration.application.application.convert.ApplicationTokenPolicyConvert;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicySaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyVO;
import org.apollo.oauth.administration.application.application.service.ApplicationTokenPolicyService;
import org.apollo.oauth.administration.application.domain.repository.ApplicationTokenPolicyRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy;
import org.apollo.oauth.administration.shared.contract.token.TokenPolicyCacheInvalidator;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 应用令牌TTL覆盖策略 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationTokenPolicyServiceImpl implements ApplicationTokenPolicyService {

    private final ApplicationTokenPolicyRepository applicationTokenPolicyRepository;
    private final ObjectProvider<TokenPolicyCacheInvalidator> tokenPolicyCacheInvalidatorProvider;

    /**
     * 分页条件查询
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @param page:                      分页入参
     * @return Page<ApplicationTokenPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public Page<ApplicationTokenPolicyVO> page(Page<ApplicationTokenPolicy> page, ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        queryPageCheck(applicationTokenPolicyDto);
        ApplicationTokenPolicy applicationTokenPolicy = convertPageQueryApplicationTokenPolicy(applicationTokenPolicyDto);
        QueryWrapper<ApplicationTokenPolicy> queryWrapper = new QueryWrapper<>(applicationTokenPolicy);
        buildPageQueryWrapper(applicationTokenPolicy, queryWrapper);
        Page<ApplicationTokenPolicy> applicationTokenPolicyPage = applicationTokenPolicyRepository.page(page, queryWrapper);
        return assignment(convertApplicationTokenPolicyVoPage(applicationTokenPolicyPage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryPageCheck(ApplicationTokenPolicyDTO applicationTokenPolicyDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @return ApplicationTokenPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationTokenPolicy convertPageQueryApplicationTokenPolicy(ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicy(applicationTokenPolicyDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param applicationTokenPolicy: 应用令牌TTL覆盖策略
     * @param queryWrapper:           查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildPageQueryWrapper(ApplicationTokenPolicy applicationTokenPolicy, QueryWrapper<ApplicationTokenPolicy> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationTokenPolicyVoPage: 分页显示VO
     * @return Page<ApplicationTokenPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationTokenPolicyVO> assignment(Page<ApplicationTokenPolicyVO> applicationTokenPolicyVoPage) {
        applicationTokenPolicyVoPage.getRecords().forEach(applicationTokenPolicyVo -> {
        });
        return applicationTokenPolicyVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<ApplicationTokenPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationTokenPolicyVO> convertApplicationTokenPolicyVoPage(Page<ApplicationTokenPolicy> page) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicyVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @return List<ApplicationTokenPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public List<ApplicationTokenPolicyVO> list(ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        queryListCheck(applicationTokenPolicyDto);
        ApplicationTokenPolicy applicationTokenPolicy = convertApplicationTokenPolicyListQuery(applicationTokenPolicyDto);
        QueryWrapper<ApplicationTokenPolicy> queryWrapper = new QueryWrapper<>(applicationTokenPolicy);
        buildListQueryWrapper(applicationTokenPolicy, queryWrapper);
        List<ApplicationTokenPolicy> applicationTokenPolicyList = applicationTokenPolicyRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationTokenPolicyVO> applicationTokenPolicyVoList = convertApplicationTokenPolicyVoList(applicationTokenPolicyList);
        return assignment(applicationTokenPolicyVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryListCheck(ApplicationTokenPolicyDTO applicationTokenPolicyDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationTokenPolicyDto: 应用令牌TTL覆盖策略DTO对象
     * @return Page<ApplicationTokenPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationTokenPolicy convertApplicationTokenPolicyListQuery(ApplicationTokenPolicyDTO applicationTokenPolicyDto) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicy(applicationTokenPolicyDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param applicationTokenPolicy: 应用令牌TTL覆盖策略
     * @param queryWrapper:           查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildListQueryWrapper(ApplicationTokenPolicy applicationTokenPolicy, QueryWrapper<ApplicationTokenPolicy> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationTokenPolicyList: 应用令牌TTL覆盖策略列表
     * @return List<ApplicationTokenPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public List<ApplicationTokenPolicyVO> convertApplicationTokenPolicyVoList(List<ApplicationTokenPolicy> applicationTokenPolicyList) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicyVoList(applicationTokenPolicyList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param applicationTokenPolicyVoList: 应用令牌TTL覆盖策略VO列表
     * @return List<ApplicationTokenPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private List<ApplicationTokenPolicyVO> assignment(List<ApplicationTokenPolicyVO> applicationTokenPolicyVoList) {
        applicationTokenPolicyVoList.forEach(applicationTokenPolicyVo -> {
        });
        return applicationTokenPolicyVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return ApplicationTokenPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public ApplicationTokenPolicyVO getById(Long id) {
        ApplicationTokenPolicy applicationTokenPolicy = applicationTokenPolicyRepository.getById(id);
        ApplicationTokenPolicyVO applicationTokenPolicyVo = convertApplicationTokenPolicyVo(applicationTokenPolicy);
        return assignment(applicationTokenPolicyVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param applicationTokenPolicy: 应用令牌TTL覆盖策略
     * @return ApplicationTokenPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationTokenPolicyVO convertApplicationTokenPolicyVo(ApplicationTokenPolicy applicationTokenPolicy) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicyVo(applicationTokenPolicy);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationTokenPolicyVo: 应用令牌TTL覆盖策略VO
     * @return ApplicationTokenPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationTokenPolicyVO assignment(ApplicationTokenPolicyVO applicationTokenPolicyVo) {
        return applicationTokenPolicyVo;
    }

    /**
     * 新增应用令牌TTL覆盖策略
     *
     * @param applicationTokenPolicySaveDto 应用令牌TTL覆盖策略新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto) {
        saveCheck(applicationTokenPolicySaveDto);
        ApplicationTokenPolicy applicationTokenPolicy = convertApplicationTokenPolicySaveModel(applicationTokenPolicySaveDto);
        boolean saved = applicationTokenPolicyRepository.save(applicationTokenPolicy);
        if (saved) {
            evictTokenPolicyCache();
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param applicationTokenPolicySaveDto: 应用令牌TTL覆盖策略保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void saveCheck(ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param applicationTokenPolicySaveDto: 应用令牌TTL覆盖策略保存Dto
     * @return ApplicationTokenPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationTokenPolicy convertApplicationTokenPolicySaveModel(ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto) {
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicy(applicationTokenPolicySaveDto);
    }

    /**
     * 修改应用令牌TTL覆盖策略
     *
     * @param applicationTokenPolicyUpdateDto 应用令牌TTL覆盖策略修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto) {
        updateCheck(applicationTokenPolicyUpdateDto);
        ApplicationTokenPolicy applicationTokenPolicy = convertUpdateApplicationTokenPolicyModel(applicationTokenPolicyUpdateDto);
        LambdaUpdateWrapper<ApplicationTokenPolicy> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(applicationTokenPolicy, lambdaUpdateWrapper);
        boolean updated = applicationTokenPolicyRepository.update(applicationTokenPolicy, lambdaUpdateWrapper);
        if (updated) {
            evictTokenPolicyCache();
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param applicationTokenPolicyUpdateDto: 应用令牌TTL覆盖策略更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void updateCheck(ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param applicationTokenPolicy: 应用令牌TTL覆盖策略
     * @param updateWrapper:          更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildUpdateWrapper(ApplicationTokenPolicy applicationTokenPolicy, LambdaUpdateWrapper<ApplicationTokenPolicy> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(ApplicationTokenPolicy::getId, applicationTokenPolicy.getId());
    }

    /**
     * 修改模型转换
     *
     * @param applicationTokenPolicyUpdateDto: 应用令牌TTL覆盖策略更新对象
     * @return ApplicationTokenPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public ApplicationTokenPolicy convertUpdateApplicationTokenPolicyModel(ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto) {
        ArgumentAssert.notNull(applicationTokenPolicyUpdateDto.getId(), "ID不能为空");
        return ApplicationTokenPolicyConvert.INSTANCE.convertApplicationTokenPolicy(applicationTokenPolicyUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        boolean removed = applicationTokenPolicyRepository.removeById(id);
        if (removed) {
            evictTokenPolicyCache();
        }
        return removed;
    }

    private void evictTokenPolicyCache() {
        TokenPolicyCacheInvalidator invalidator = tokenPolicyCacheInvalidatorProvider.getIfAvailable();
        if (invalidator != null) {
            invalidator.evictAll();
        }
    }
}
