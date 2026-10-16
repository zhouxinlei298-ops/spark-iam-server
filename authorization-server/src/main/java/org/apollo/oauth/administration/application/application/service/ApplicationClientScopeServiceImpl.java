package org.apollo.oauth.administration.application.application.service;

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
import org.apollo.oauth.administration.application.application.convert.ApplicationClientScopeConvert;
import org.apollo.oauth.administration.application.application.model.ApplicationClientScopeDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientScopeSaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientScopeUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientScopeVO;
import org.apollo.oauth.administration.application.application.service.ApplicationClientScopeService;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientScope;
import org.apollo.oauth.administration.platform.domain.repository.OauthScopeRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.OauthScope;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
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
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
     * @param page:                      分页入参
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
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryPageCheck(ApplicationClientScopeDTO applicationClientScopeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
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
     * @param applicationClientScope: 客户端Scope关联表
     * @param queryWrapper:           查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildPageQueryWrapper(ApplicationClientScope applicationClientScope, QueryWrapper<ApplicationClientScope> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationClientScopeVoPage: 分页显示VO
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
     * @param page: 分页显示VO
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
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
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
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryListCheck(ApplicationClientScopeDTO applicationClientScopeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationClientScopeDto: 客户端Scope关联表DTO对象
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
     * @param applicationClientScope: 客户端Scope关联表
     * @param queryWrapper:           查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildListQueryWrapper(ApplicationClientScope applicationClientScope, QueryWrapper<ApplicationClientScope> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationClientScopeList: 客户端Scope关联表列表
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
     * @param applicationClientScopeVoList: 客户端Scope关联表VO列表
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
     * @param id: id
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
     * @param applicationClientScope: 客户端Scope关联表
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
     * @param applicationClientScopeVo: 客户端Scope关联表VO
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
        return applicationClientScopeRepository.save(applicationClientScope);
    }

    /**
     * 保存检查
     *
     * @param applicationClientScopeSaveDto: 客户端Scope关联表保存Dto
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
     * @param applicationClientScopeSaveDto: 客户端Scope关联表保存Dto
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
        updateCheck(applicationClientScopeUpdateDto);
        ApplicationClientScope applicationClientScope = convertUpdateApplicationClientScopeModel(applicationClientScopeUpdateDto);
        ApplicationClientScope existing = applicationClientScopeRepository.getById(applicationClientScope.getId());
        applicationClientScope.setAppId(existing.getAppId());
        applicationClientScope.setScopeCode(existing.getScopeCode());
        applicationClientScope.setTenantId(existing.getTenantId());
        LambdaUpdateWrapper<ApplicationClientScope> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(applicationClientScope, lambdaUpdateWrapper);
        return applicationClientScopeRepository.update(applicationClientScope, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param applicationClientScopeUpdateDto: 客户端Scope关联表更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void updateCheck(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto) {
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
    }

    /**
     * 构建修改条件
     *
     * @param applicationClientScope: 客户端Scope关联表
     * @param updateWrapper:          更新Wrapper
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
     * @param applicationClientScopeUpdateDto: 客户端Scope关联表更新对象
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
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        ArgumentAssert.notNull(applicationClientScopeRepository.getById(id), "客户端Scope关联不存在");
        return applicationClientScopeRepository.removeById(id);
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
