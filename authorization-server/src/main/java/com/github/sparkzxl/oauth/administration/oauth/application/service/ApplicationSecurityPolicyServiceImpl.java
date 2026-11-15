package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationSecurityPolicyConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用安全策略服务实现。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Service
@RequiredArgsConstructor
public class ApplicationSecurityPolicyServiceImpl implements ApplicationSecurityPolicyService {

    private final ApplicationSecurityPolicyRepository policyRepository;
    private final ApplicationRepository applicationRepository;
    private final ObjectMapper objectMapper;
    private final ClientAuthenticationSecurityGuard securityGuard;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ApplicationSecurityPolicyVO> page(Page<ApplicationSecurityPolicy> page,
                                                  ApplicationSecurityPolicyDTO request) {
        String tenantId = currentTenantId();
        Page<ApplicationSecurityPolicy> result = policyRepository.page(page,
                new LambdaQueryWrapper<ApplicationSecurityPolicy>()
                        .eq(ApplicationSecurityPolicy::getTenantId, tenantId)
                        .eq(StringUtils.isNotBlank(request == null ? null : request.getAppId()),
                                ApplicationSecurityPolicy::getAppId, request == null ? null : request.getAppId()));
        Page<ApplicationSecurityPolicyVO> view = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        view.setRecords(result.getRecords().stream().map(this::toView).collect(Collectors.toList()));
        return view;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationSecurityPolicyVO> list(ApplicationSecurityPolicyDTO request) {
        String tenantId = currentTenantId();
        return policyRepository.list(new LambdaQueryWrapper<ApplicationSecurityPolicy>().last(QueryLimiter.listLimitSql())
                        .eq(ApplicationSecurityPolicy::getTenantId, tenantId)
                        .eq(StringUtils.isNotBlank(request == null ? null : request.getAppId()),
                                ApplicationSecurityPolicy::getAppId, request == null ? null : request.getAppId()))
                .stream().map(this::toView).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationSecurityPolicyVO getById(Long id) {
        return toView(requireOwned(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ApplicationSecurityPolicySaveDTO request) {
        ArgumentAssert.notNull(request, "应用安全策略不能为空");
        Application application = requireOwnedApplication(request.getAppId());
        ArgumentAssert.isTrue(policyRepository.getOne(new LambdaQueryWrapper<ApplicationSecurityPolicy>()
                        .eq(ApplicationSecurityPolicy::getAppId, application.getAppId())) == null,
                "应用已配置认证安全策略，请使用更新接口");
        ApplicationSecurityPolicy policy = new ApplicationSecurityPolicy()
                .setAppId(application.getAppId())
                .setTenantId(application.getTenantId())
                .setClientAuthMaxAttempts(request.getClientAuthMaxAttempts())
                .setCredentialAuthMaxAttempts(request.getCredentialAuthMaxAttempts())
                .setAttemptWindowSeconds(request.getAttemptWindowSeconds())
                .setLockDurationSeconds(request.getLockDurationSeconds())
                .setIpAllowlist(normalizeJson(request.getIpAllowlist()))
                .setIpBlocklist(normalizeJson(request.getIpBlocklist()));
        validator().validate(policy);
        return policyRepository.save(policy);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateById(ApplicationSecurityPolicyUpdateDTO request) {
        ArgumentAssert.notNull(request, "应用安全策略不能为空");
        ArgumentAssert.notNull(request.getId(), "ID不能为空");
        ApplicationSecurityPolicy existing = requireOwned(request.getId());
        ArgumentAssert.isTrue(StringUtils.isBlank(request.getAppId()) || existing.getAppId().equals(request.getAppId()),
                "更新时不允许变更应用ID");
        if (request.getClientAuthMaxAttempts() != null) {
            existing.setClientAuthMaxAttempts(request.getClientAuthMaxAttempts());
        }
        if (request.getCredentialAuthMaxAttempts() != null) {
            existing.setCredentialAuthMaxAttempts(request.getCredentialAuthMaxAttempts());
        }
        if (request.getAttemptWindowSeconds() != null) {
            existing.setAttemptWindowSeconds(request.getAttemptWindowSeconds());
        }
        if (request.getLockDurationSeconds() != null) {
            existing.setLockDurationSeconds(request.getLockDurationSeconds());
        }
        if (request.getIpAllowlist() != null) {
            existing.setIpAllowlist(normalizeJson(request.getIpAllowlist()));
        }
        if (request.getIpBlocklist() != null) {
            existing.setIpBlocklist(normalizeJson(request.getIpBlocklist()));
        }
        validator().validate(existing);
        return policyRepository.updateById(existing);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return policyRepository.removeById(requireOwned(id).getId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean unlock(String appId) {
        Application application = requireOwnedApplication(appId);
        securityGuard.unlock(application.getTenantId(), application.getAppId());
        return true;
    }

    private ApplicationSecurityPolicy requireOwned(Long id) {
        ArgumentAssert.notNull(id, "ID不能为空");
        ApplicationSecurityPolicy policy = policyRepository.getById(id);
        ArgumentAssert.notNull(policy, "应用安全策略不存在");
        ArgumentAssert.isTrue(currentTenantId().equals(policy.getTenantId()), "无权访问其他租户的应用安全策略");
        return policy;
    }

    private Application requireOwnedApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        ArgumentAssert.isTrue(currentTenantId().equals(application.getTenantId()), "无权配置其他租户的应用安全策略");
        return application;
    }

    private ApplicationSecurityPolicyValidator validator() {
        return new ApplicationSecurityPolicyValidator(objectMapper);
    }

    private String normalizeJson(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }

    private ApplicationSecurityPolicyVO toView(ApplicationSecurityPolicy policy) {
        return ApplicationSecurityPolicyConvert.INSTANCE.convertApplicationSecurityPolicyVo(policy);
    }

    private String currentTenantId() {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notBlank(tenantId, "租户上下文不能为空");
        return tenantId;
    }
}
