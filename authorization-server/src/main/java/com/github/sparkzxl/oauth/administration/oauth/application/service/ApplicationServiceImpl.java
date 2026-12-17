package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2PkceMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ResponseTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.*;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 应用信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
@SuppressWarnings(value = "all")
public class ApplicationServiceImpl implements ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationClientSecretRepository applicationClientSecretRepository;
    private final ApplicationMfaRepository applicationMfaRepository;
    private final ApplicationResourceRepository applicationResourceRepository;
    private final ApplicationClientScopeRepository applicationClientScopeRepository;
    private final ApplicationClientPolicyRepository applicationClientPolicyRepository;
    private final ApplicationScopeUserRepository applicationScopeUserRepository;
    private final ApplicationProvisioningPolicy applicationProvisioningPolicy;
    private final ApplicationClientFlowProvisioner tenantAuthenticationFlowProvisioner;
    private final ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    private final CurrentTenantProvider currentTenantProvider;
    private final ApplicationClientSecretMirrorService secretMirrorService;
    private final ApplicationSecurityPolicyRepository applicationSecurityPolicyRepository;

    /**
     * 分页条件查询
     *
     * @param applicationDto 应用DTO对象
     * @param page 分页入参
     * @return Page<ApplicationVO>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    public Page<ApplicationVO> page(Page<Application> page, ApplicationDTO applicationDto) {
        queryPageCheck(applicationDto);
        Application application = convertPageQueryApplication(applicationDto);
        QueryWrapper<Application> queryWrapper = new QueryWrapper<>(application);
        buildPageQueryWrapper(application, queryWrapper);
        Page<Application> applicationPage = applicationRepository.page(page, queryWrapper);
        return stripPageSecrets(convertApplicationVoPage(applicationPage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationDto 应用DTO对象
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void queryPageCheck(ApplicationDTO applicationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationDto 应用DTO对象
     * @return Application
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private Application convertPageQueryApplication(ApplicationDTO applicationDto) {
        return ApplicationConvert.INSTANCE.convertApplication(applicationDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param application 应用
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void buildPageQueryWrapper(Application application, QueryWrapper<Application> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationVoPage 分页显示VO
     * @return Page<Application>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private Page<ApplicationVO> stripPageSecrets(Page<ApplicationVO> applicationVoPage) {
        // 分页与列表不下发密钥（ADR-0018，2026-12-09 用户裁决）：列表场景的密钥只能通过附件下载获取，
        // 因此既不回显，也不再为列表去查哈希行。
        stripSecrets(applicationVoPage.getRecords());
        return applicationVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Application>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private Page<ApplicationVO> convertApplicationVoPage(Page<Application> page) {
        return ApplicationConvert.INSTANCE.convertApplicationVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationDto 应用DTO对象
     * @return List<ApplicationVO>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    public List<ApplicationVO> list(ApplicationDTO applicationDto) {
        queryListCheck(applicationDto);
        Application application = convertApplicationListQuery(applicationDto);
        QueryWrapper<Application> queryWrapper = new QueryWrapper<>(application);
        buildListQueryWrapper(application, queryWrapper);
        List<Application> applicationList = applicationRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationVO> applicationVoList = convertApplicationVoList(applicationList);
        return stripListSecrets(applicationVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationDto 应用DTO对象
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void queryListCheck(ApplicationDTO applicationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationDto 应用DTO对象
     * @return Page<Application>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private Application convertApplicationListQuery(ApplicationDTO applicationDto) {
        return ApplicationConvert.INSTANCE.convertApplication(applicationDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param application 应用
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void buildListQueryWrapper(Application application, QueryWrapper<Application> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationList 应用列表
     * @return List<ApplicationVO>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    public List<ApplicationVO> convertApplicationVoList(List<Application> applicationList) {
        return ApplicationConvert.INSTANCE.convertApplicationVoList(applicationList);
    }

    /**
     * 集合,剥离密钥字段
     *
     * @param applicationVoList 应用VO列表
     * @return List<Application>
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private List<ApplicationVO> stripListSecrets(List<ApplicationVO> applicationVoList) {
        // 与分页同一出口规则：列表不下发密钥，密钥只能通过附件下载获取。
        stripSecrets(applicationVoList);
        return applicationVoList;
    }

    private void stripSecrets(List<ApplicationVO> views) {
        if (views == null) {
            return;
        }
        for (ApplicationVO view : views) {
            if (view != null) {
                // 视图上该字段为空即不序列化：分页与列表的响应里不会再出现 appSecret。
                view.setAppSecret(null);
            }
        }
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ApplicationVO
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    public ApplicationVO getById(Long id) {
        Application application = applicationRepository.getById(id);
        ApplicationVO applicationVo = convertApplicationVo(application);
        return enhanceResult(applicationVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationVO getByAppId(String appId) {
        Application application = applicationRepository.getByAppId(appId);
        ApplicationVO applicationVo = convertApplicationVo(application);
        return enhanceResult(applicationVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param application 应用
     * @return ApplicationVO
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private ApplicationVO convertApplicationVo(Application application) {
        return ApplicationConvert.INSTANCE.convertApplicationVo(application);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationVO 应用VO
     * @return Application
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private ApplicationVO enhanceResult(ApplicationVO applicationVO) {
        // 读时门控（ADR-0018）：详情的 appSecret 必须是当前有效密钥的明文，与哈希行不一致（轮换后脱节）时不下发。
        // 详情与附件下载是仅有的两个明文出口；分页与列表不下发密钥。
        secretMirrorService.applyDisplayGate(Collections.singletonList(applicationVO));
        return applicationVO;
    }

    /**
     * 新增应用
     *
     * @param applicationSaveDto 应用新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationSaveDTO applicationSaveDto) {
        saveCheck(applicationSaveDto);
        String tenantId = currentTenantProvider.currentTenantId();
        tenantId = StringUtils.trimToNull(tenantId);
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        Application application = convertApplicationSaveModel(applicationSaveDto);
        // 租户只来自请求上下文；请求体里的 tenantId 仅作为兼容字段保留，创建时必须覆盖，防止跨租户写入。
        application.setTenantId(tenantId);
        AppTypeEnum appType = requiredAppType(applicationSaveDto.getAppType());
        application.setAppType(appType.getCode());
        validateProtocolInput(appType, applicationSaveDto);
        boolean generatedApplicationId = StringUtils.isBlank(applicationSaveDto.getAppId());
        String applicationId = resolveApplicationId(applicationSaveDto.getAppId(), tenantId,
                applicationSaveDto.getRequestKey());
        applicationSaveDto.setAppId(applicationId);
        application.setAppId(applicationId);
        application.setAppSecret(applicationProvisioningPolicy.appSecret(application));
        ApplicationClient applicationClient = applicationProvisioningPolicy.defaultClient(application);
        if (StringUtils.isNotBlank(applicationSaveDto.getRedirectUri())) {
            applicationClient.setRedirectUri(applicationSaveDto.getRedirectUri());
            applicationClient.setLogoutRedirectUri(applicationSaveDto.getLogoutRedirectUri());
            // 公共客户端准入只允许 authorization_code；refresh_token 仅授予可信服务端客户端。
            applicationClient.setGrantTypes(AppTypeEnum.SERVER.getCode().equalsIgnoreCase(application.getAppType())
                    ? String.join(" ", OAuth2Grant.AUTHORIZATION_CODE.value(), OAuth2Grant.REFRESH_TOKEN.value())
                    : OAuth2Grant.AUTHORIZATION_CODE.value());
            applicationClient.setResponseTypeCode(OAuth2ResponseTypes.CODE);
            applicationClient.setResponseTypes(OAuth2ResponseTypes.CODE);
            applicationClient.setEnablePkce(Boolean.TRUE);
            applicationClient.setCodeChallengeMethod(OAuth2PkceMethods.S256);
        }
        ApplicationClientSecret clientSecret = applicationProvisioningPolicy.defaultClientSecret(application);
        Set<String> scopeCodes = applicationProvisioningPolicy.defaultScopeCodes(applicationClient);
        applicationClientAdmissionValidator.validate(application, applicationClient, null,
                clientSecret == null ? Collections.emptySet() : Collections.singleton(clientSecret.getSecretHash()));
        boolean saved;
        try {
            saved = applicationRepository.save(application);
        } catch (CreationRequestConflictException exception) {
            if (!generatedApplicationId) {
                ArgumentAssert.isTrue(false, exception.getMessage());
            }
            throw exception;
        }
        if (saved) {
            applicationProtocolProfileRepository.createDefault(application.getAppId(), application.getTenantId(), application.getCreatedBy());
            applicationClientRepository.save(applicationClient);
            applicationSecurityPolicyRepository.save(defaultSecurityPolicy(application));
            applicationClientPolicyRepository.save(new com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy()
                    .setAppId(application.getAppId())
                    // 产品裁决（2026-11-10）：新建普通三方 client 默认免确认；免确认仍必须由
                    // 与当前 SSO 会话绑定的 id_token_hint 证明，需要确认的客户端显式改为 CONFIRMATION_REQUIRED。
                    .setLogoutConfirmationPolicy(com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy
                            .CONFIRMATION_NOT_REQUIRED.name()));
            tenantAuthenticationFlowProvisioner.bindClient(application, applicationClient);
            applicationClientScopeRepository.replaceByAppId(application.getTenantId(), applicationId, scopeCodes);
            if (clientSecret != null) {
                applicationClientSecretRepository.save(clientSecret);
            }
            for (ApplicationMfa applicationMfa : applicationProvisioningPolicy.defaultMfa(applicationId)) {
                applicationMfaRepository.save(applicationMfa);
            }
        }
        return saved;
    }

    /**
     * 新建应用默认认证安全策略：与前端安全策略表单默认值保持一致（5/5/900/900）。
     *
     * <p>认证尝试防护在策略缺失时按 fail-closed 拒绝登录，因此应用创建同事务落一条默认策略，
     * 避免新应用必须人工进入「安全策略」保存后才能登录。</p>
     *
     * @param application 已保存的应用
     * @return 默认安全策略
     */
    private ApplicationSecurityPolicy defaultSecurityPolicy(Application application) {
        return new ApplicationSecurityPolicy()
                .setAppId(application.getAppId())
                .setTenantId(application.getTenantId())
                .setClientAuthMaxAttempts(5)
                .setCredentialAuthMaxAttempts(5)
                .setAttemptWindowSeconds(900)
                .setLockDurationSeconds(900);
    }

    /**
     * 保存检查
     *
     * @param applicationSaveDto 应用保存Dto
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void saveCheck(ApplicationSaveDTO applicationSaveDto) {
        ArgumentAssert.notNull(applicationSaveDto, "应用创建参数不能为空");
    }

    private AppTypeEnum requiredAppType(String code) {
        String normalizedCode = StringUtils.trimToEmpty(code).toLowerCase();
        AppTypeEnum matched = null;
        for (AppTypeEnum value : AppTypeEnum.values()) {
            if (value.getCode().equals(normalizedCode)) {
                matched = value;
                break;
            }
        }
        ArgumentAssert.isTrue(matched != null, "应用类型必须是 SERVER、PC、APP 或 WAP");
        return matched;
    }

    private void validateProtocolInput(AppTypeEnum appType, ApplicationSaveDTO applicationSaveDto) {
        boolean redirectConfigured = StringUtils.isNotBlank(applicationSaveDto.getRedirectUri());
        boolean logoutConfigured = StringUtils.isNotBlank(applicationSaveDto.getLogoutRedirectUri());
        if (appType == AppTypeEnum.SERVER) {
            // SERVER 默认是非浏览器协议（refresh/password/CA），可以没有浏览器回调。
            // 只有显式配置登录回调时才升级为 authorization_code；注销回调不能脱离登录回调单独存在。
            ArgumentAssert.isTrue(!logoutConfigured || redirectConfigured,
                    "服务端应用配置注销回调时必须同时配置登录回调");
            return;
        }
        // PC/APP/WAP 是公共客户端，默认即 authorization_code + PKCE；没有回调就无法完成授权码流程。
        ArgumentAssert.isTrue(redirectConfigured,
                appType.getDesc() + "必须配置登录回调");
    }

    private String resolveApplicationId(String requestedId, String tenantId, String requestKey) {
        String applicationId = requestedId == null ? "" : requestedId.trim();
        boolean generatedApplicationId = applicationId.isEmpty();
        if (applicationId.isEmpty()) {
            ArgumentAssert.notBlank(requestKey, "留空自动生成应用标识必须携带Idempotency-Key");
            applicationId = "AP" + RequestKeyDeriver.unsignedDecimal(
                    RequestKeyDeriver.derivation("application:create")
                            .scope(tenantId)
                            .requestKey(requestKey)
                            .build(),
                    64);
        } else {
            ArgumentAssert.isTrue(applicationId.matches("[a-z][a-z0-9-]{0,63}"),
                    "应用标识须以小写字母开头，仅支持小写字母、数字和连字符，长度不超过64");
            ArgumentAssert.isTrue(!applicationId.matches("(?i)ap[0-9]+"),
                    "应用标识不能占用系统自动生成的AP数字命名空间");
        }
        if (applicationRepository.existsByAppIdGlobally(applicationId)) {
            if (generatedApplicationId) {
                throw new CreationRequestConflictException("application", applicationId,
                        "该创建请求可能已提交，请勿重复创建");
            }
            ArgumentAssert.isTrue(false, "应用标识已被使用，请更换");
        }
        return applicationId;
    }

    /**
     * 新增模型转换
     *
     * @param applicationSaveDto 应用保存Dto
     * @return Application
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private Application convertApplicationSaveModel(ApplicationSaveDTO applicationSaveDto) {
        return ApplicationConvert.INSTANCE.convertApplication(applicationSaveDto);
    }

    /**
     * 修改应用
     *
     * @param applicationUpdateDto 应用修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ApplicationUpdateDTO applicationUpdateDto) {
        updateCheck(applicationUpdateDto);
        Application application = convertUpdateApplicationModel(applicationUpdateDto);
        return applicationRepository.updateById(application);
    }

    /**
     * 更新检查
     *
     * @param applicationUpdateDto 应用更新对象
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void updateCheck(ApplicationUpdateDTO applicationUpdateDto) {
        ArgumentAssert.notNull(applicationUpdateDto.getId(), "应用主键ID不能为空");
    }

    /**
     * 构建修改条件
     *
     * @param application 应用
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-05-05
     */
    private void buildUpdateWrapper(Application application, LambdaUpdateWrapper<Application> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Application::getId, application.getId());
    }

    /**
     * 修改模型转换
     *
     * @param applicationUpdateDto 应用更新对象
     * @return Application
     * @author zhouxinlei
     * @since 2023-05-05
     */
    public Application convertUpdateApplicationModel(ApplicationUpdateDTO applicationUpdateDto) {
        ArgumentAssert.notNull(applicationUpdateDto.getId(), "ID不能为空");
        return ApplicationConvert.INSTANCE.convertApplication(applicationUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-05-05
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        Application application = applicationRepository.getById(id);
        boolean removed = applicationRepository.removeById(id);
        if (removed) {
            applicationProtocolProfileRepository.removeForApplication(application.getAppId(), application.getTenantId());
            applicationClientRepository.removeByAppId(application.getAppId());
            applicationMfaRepository.removeByAppId(application.getAppId());
            applicationResourceRepository.removeByAppId(application.getAppId());
            applicationClientScopeRepository.removeByAppId(application.getAppId());
            applicationScopeUserRepository.removeByAppId(application.getAppId());
        }
        return removed;
    }
}
