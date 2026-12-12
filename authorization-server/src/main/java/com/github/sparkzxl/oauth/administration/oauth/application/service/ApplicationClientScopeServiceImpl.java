package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationClientScopeConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientScopeService;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 客户端Scope关联表 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationClientScopeServiceImpl implements ApplicationClientScopeService {

    private final ApplicationClientScopeRepository applicationClientScopeRepository;
    private final ApplicationRepository applicationRepository;
    private final OauthScopeRepository oauthScopeRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @param page 分页入参
     * @return Page<ApplicationClientScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public Page<ApplicationClientScopeVO> page(Page<ApplicationClientScope> page, ApplicationClientScopeDTO applicationClientScopeDto) {
        queryPageCheck(applicationClientScopeDto);
        ApplicationClientScope applicationClientScope = convertPageQueryApplicationClientScope(applicationClientScopeDto);
        QueryWrapper<ApplicationClientScope> queryWrapper = new QueryWrapper<>(applicationClientScope);
        buildPageQueryWrapper(applicationClientScope, queryWrapper);
        Page<ApplicationClientScope> applicationClientScopePage = applicationClientScopeRepository.page(page, queryWrapper);
        return assignment(convertApplicationClientScopeVoPage(applicationClientScopePage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryPageCheck(ApplicationClientScopeDTO applicationClientScopeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @return ApplicationClientScope
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScope convertPageQueryApplicationClientScope(ApplicationClientScopeDTO applicationClientScopeDto) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScope(applicationClientScopeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param applicationClientScope 客户端Scope关联表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildPageQueryWrapper(ApplicationClientScope applicationClientScope, QueryWrapper<ApplicationClientScope> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationClientScopeVoPage 分页显示VO
     * @return Page<ApplicationClientScope>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationClientScopeVO> assignment(Page<ApplicationClientScopeVO> applicationClientScopeVoPage) {
        applicationClientScopeVoPage.getRecords().forEach(applicationClientScopeVo -> {
        });
        return applicationClientScopeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<ApplicationClientScope>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationClientScopeVO> convertApplicationClientScopeVoPage(Page<ApplicationClientScope> page) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScopeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @return List<ApplicationClientScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public List<ApplicationClientScopeVO> list(ApplicationClientScopeDTO applicationClientScopeDto) {
        queryListCheck(applicationClientScopeDto);
        ApplicationClientScope applicationClientScope = convertApplicationClientScopeListQuery(applicationClientScopeDto);
        QueryWrapper<ApplicationClientScope> queryWrapper = new QueryWrapper<>(applicationClientScope);
        buildListQueryWrapper(applicationClientScope, queryWrapper);
        List<ApplicationClientScope> applicationClientScopeList = applicationClientScopeRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationClientScopeVO> applicationClientScopeVoList = convertApplicationClientScopeVoList(applicationClientScopeList);
        return assignment(applicationClientScopeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryListCheck(ApplicationClientScopeDTO applicationClientScopeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @return Page<ApplicationClientScope>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScope convertApplicationClientScopeListQuery(ApplicationClientScopeDTO applicationClientScopeDto) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScope(applicationClientScopeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param applicationClientScope 客户端Scope关联表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildListQueryWrapper(ApplicationClientScope applicationClientScope, QueryWrapper<ApplicationClientScope> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationClientScopeList 客户端Scope关联表列表
     * @return List<ApplicationClientScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public List<ApplicationClientScopeVO> convertApplicationClientScopeVoList(List<ApplicationClientScope> applicationClientScopeList) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScopeVoList(applicationClientScopeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param applicationClientScopeVoList 客户端Scope关联表VO列表
     * @return List<ApplicationClientScope>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private List<ApplicationClientScopeVO> assignment(List<ApplicationClientScopeVO> applicationClientScopeVoList) {
        applicationClientScopeVoList.forEach(applicationClientScopeVo -> {
        });
        return applicationClientScopeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ApplicationClientScopeVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public ApplicationClientScopeVO getById(Long id) {
        ApplicationClientScope applicationClientScope = applicationClientScopeRepository.getById(id);
        ApplicationClientScopeVO applicationClientScopeVo = convertApplicationClientScopeVo(applicationClientScope);
        return assignment(applicationClientScopeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param applicationClientScope 客户端Scope关联表
     * @return ApplicationClientScopeVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScopeVO convertApplicationClientScopeVo(ApplicationClientScope applicationClientScope) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScopeVo(applicationClientScope);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationClientScopeVo 客户端Scope关联表VO
     * @return ApplicationClientScope
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScopeVO assignment(ApplicationClientScopeVO applicationClientScopeVo) {
        return applicationClientScopeVo;
    }

    /**
     * 新增客户端Scope关联表
     *
     * @param applicationClientScopeSaveDto 客户端Scope关联表新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationClientScopeSaveDTO applicationClientScopeSaveDto) {
        saveCheck(applicationClientScopeSaveDto);
        ApplicationClientScope applicationClientScope = convertApplicationClientScopeSaveModel(applicationClientScopeSaveDto);
        applicationClientScope.setTenantId(requireApplication(applicationClientScope.getAppId()).getTenantId());
        boolean saved = applicationClientScopeRepository.save(applicationClientScope);
        if (saved) {
            applicationClientScopeRepository.evictProtocolCacheByAppId(applicationClientScope.getAppId());
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param applicationClientScopeSaveDto 客户端Scope关联表保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void saveCheck(ApplicationClientScopeSaveDTO applicationClientScopeSaveDto) {
        validateActiveScope(applicationClientScopeSaveDto.getScopeCode());
        requireApplication(applicationClientScopeSaveDto.getAppId());
    }

    /**
     * 新增模型转换
     *
     * @param applicationClientScopeSaveDto 客户端Scope关联表保存Dto
     * @return ApplicationClientScope
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScope convertApplicationClientScopeSaveModel(ApplicationClientScopeSaveDTO applicationClientScopeSaveDto) {
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScope(applicationClientScopeSaveDto);
    }

    /**
     * 修改客户端Scope关联表
     *
     * @param applicationClientScopeUpdateDto 客户端Scope关联表修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto) {
        ApplicationClientScope existing = updateCheck(applicationClientScopeUpdateDto);
        ApplicationClientScope applicationClientScope = convertUpdateApplicationClientScopeModel(applicationClientScopeUpdateDto);
        applicationClientScope.setAppId(existing.getAppId());
        applicationClientScope.setScopeCode(existing.getScopeCode());
        applicationClientScope.setTenantId(existing.getTenantId());
        LambdaUpdateWrapper<ApplicationClientScope> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(applicationClientScope, lambdaUpdateWrapper);
        boolean updated = applicationClientScopeRepository.update(applicationClientScope, lambdaUpdateWrapper);
        if (updated) {
            applicationClientScopeRepository.evictProtocolCacheByAppId(existing.getAppId());
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param applicationClientScopeUpdateDto 客户端Scope关联表更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientScope updateCheck(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto) {
        ArgumentAssert.notNull(applicationClientScopeUpdateDto.getId(), "ID不能为空");
        ApplicationClientScope existing = applicationClientScopeRepository.getById(applicationClientScopeUpdateDto.getId());
        ArgumentAssert.notNull(existing, "客户端Scope关联不存在");
        ArgumentAssert.isTrue(StringUtils.isBlank(applicationClientScopeUpdateDto.getAppId())
                        || StringUtils.equals(existing.getAppId(), applicationClientScopeUpdateDto.getAppId()),
                "客户端Scope关联不允许变更应用");
        ArgumentAssert.isTrue(StringUtils.isBlank(applicationClientScopeUpdateDto.getScopeCode())
                        || StringUtils.equals(existing.getScopeCode(), applicationClientScopeUpdateDto.getScopeCode()),
                "客户端Scope关联不允许变更Scope");
        validateActiveScope(existing.getScopeCode());
        return existing;
    }

    /**
     * 构建修改条件
     *
     * @param applicationClientScope 客户端Scope关联表
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildUpdateWrapper(ApplicationClientScope applicationClientScope, LambdaUpdateWrapper<ApplicationClientScope> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(ApplicationClientScope::getId, applicationClientScope.getId());
    }

    /**
     * 修改模型转换
     *
     * @param applicationClientScopeUpdateDto 客户端Scope关联表更新对象
     * @return ApplicationClientScope
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public ApplicationClientScope convertUpdateApplicationClientScopeModel(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto) {
        ArgumentAssert.notNull(applicationClientScopeUpdateDto.getId(), "ID不能为空");
        return ApplicationClientScopeConvert.INSTANCE.convertApplicationClientScope(applicationClientScopeUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        ApplicationClientScope existing = applicationClientScopeRepository.getById(id);
        ArgumentAssert.notNull(existing, "客户端Scope关联不存在");
        boolean deleted = applicationClientScopeRepository.removeById(id);
        if (deleted) {
            applicationClientScopeRepository.evictProtocolCacheByAppId(existing.getAppId());
        }
        return deleted;
    }

    private Application requireApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用Scope关联");
        return application;
    }

    private void validateActiveScope(String scopeCode) {
        ArgumentAssert.notBlank(scopeCode, "Scope编码不能为空");
        OauthScope scope = oauthScopeRepository.listByScopeCodes(Collections.singleton(scopeCode.trim())).stream()
                .findFirst().orElse(null);
        ArgumentAssert.isTrue(scope != null && Boolean.TRUE.equals(scope.getStatus()), "Scope不存在或已停用");
    }
}
