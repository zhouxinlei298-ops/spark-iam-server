package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.core.util.StrPool;
import com.github.sparkzxl.iam.core.oauth2.OAuth2PkceMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ResponseTypes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationClientConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientService;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 应用客户端配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationClientServiceImpl implements ApplicationClientService {

    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationClientScopeRepository applicationClientScopeRepository;
    private final OauthScopeRepository oauthScopeRepository;
    private final ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @param page 分页入参
     * @return Page<ApplicationClientVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public Page<ApplicationClientVO> page(Page<ApplicationClient> page, ApplicationClientDTO applicationClientDto) {
        queryPageCheck(applicationClientDto);
        ApplicationClient applicationClient = convertPageQueryApplicationClient(applicationClientDto);
        QueryWrapper<ApplicationClient> queryWrapper = new QueryWrapper<>(applicationClient);
        buildPageQueryWrapper(applicationClient, queryWrapper);
        Page<ApplicationClient> applicationClientPage = applicationClientRepository.page(page, queryWrapper);
        return enhancePageResult(convertApplicationClientVoPage(applicationClientPage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void queryPageCheck(ApplicationClientDTO applicationClientDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @return ApplicationClient
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private ApplicationClient convertPageQueryApplicationClient(ApplicationClientDTO applicationClientDto) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClient(applicationClientDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param applicationClient 应用客户端配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildPageQueryWrapper(ApplicationClient applicationClient, QueryWrapper<ApplicationClient> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationClientVoPage 分页显示VO
     * @return Page<ApplicationClient>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private Page<ApplicationClientVO> enhancePageResult(Page<ApplicationClientVO> applicationClientVoPage) {
        applicationClientVoPage.getRecords().forEach(applicationClientVo -> {
        });
        return applicationClientVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<ApplicationClient>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private Page<ApplicationClientVO> convertApplicationClientVoPage(Page<ApplicationClient> page) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClientVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @return List<ApplicationClientVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public List<ApplicationClientVO> list(ApplicationClientDTO applicationClientDto) {
        queryListCheck(applicationClientDto);
        ApplicationClient applicationClient = convertApplicationClientListQuery(applicationClientDto);
        QueryWrapper<ApplicationClient> queryWrapper = new QueryWrapper<>(applicationClient);
        buildListQueryWrapper(applicationClient, queryWrapper);
        List<ApplicationClient> applicationClientList = applicationClientRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationClientVO> applicationClientVoList = convertApplicationClientVoList(applicationClientList);
        return enhanceListResult(applicationClientVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void queryListCheck(ApplicationClientDTO applicationClientDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @return Page<ApplicationClient>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private ApplicationClient convertApplicationClientListQuery(ApplicationClientDTO applicationClientDto) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClient(applicationClientDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param applicationClient 应用客户端配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildListQueryWrapper(ApplicationClient applicationClient, QueryWrapper<ApplicationClient> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationClientList 应用客户端配置列表
     * @return List<ApplicationClientVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    public List<ApplicationClientVO> convertApplicationClientVoList(List<ApplicationClient> applicationClientList) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClientVoList(applicationClientList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param applicationClientVoList 应用客户端配置VO列表
     * @return List<ApplicationClient>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private List<ApplicationClientVO> enhanceListResult(List<ApplicationClientVO> applicationClientVoList) {
        applicationClientVoList.forEach(applicationClientVo -> {
        });
        return applicationClientVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ApplicationClientVO
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public ApplicationClientVO getById(Long id) {
        ApplicationClient applicationClient = applicationClientRepository.getById(id);
        ApplicationClientVO applicationClientVo = convertApplicationClientVo(applicationClient);
        return enhanceResult(applicationClientVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClientVO getByAppId(String appId) {
        ApplicationClient applicationClient = applicationClientRepository.getByAppId(appId);
        ApplicationClientVO applicationClientVo = convertApplicationClientVo(applicationClient);
        return enhanceResult(applicationClientVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param applicationClient 应用客户端配置
     * @return ApplicationClientVO
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private ApplicationClientVO convertApplicationClientVo(ApplicationClient applicationClient) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClientVo(applicationClient);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationClientVo 应用客户端配置VO
     * @return ApplicationClient
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private ApplicationClientVO enhanceResult(ApplicationClientVO applicationClientVo) {
        if (ObjectUtils.isNotEmpty(applicationClientVo)) {
            List<ApplicationClientScope> associations = applicationClientScopeRepository
                    .listByAppId(applicationClientVo.getAppId());
            List<String> scopeList = associations.isEmpty()
                    ? splitScopes(applicationClientVo.getScopes())
                    : associations.stream().map(ApplicationClientScope::getScopeCode).collect(Collectors.toList());
            applicationClientVo.setScopeList(scopeList);
            List<String> grantTypeList = splitScopes(applicationClientVo.getGrantTypes());
            applicationClientVo.setGrantTypeList(grantTypeList);
            List<String> responseTypeList = splitScopes(applicationClientVo.getResponseTypes());
            applicationClientVo.setResponseTypeList(responseTypeList);
            List<String> responseTypeCodeList = splitScopes(applicationClientVo.getResponseTypeCode());
            applicationClientVo.setResponseTypeCodeList(responseTypeCodeList);
        }
        return applicationClientVo;
    }

    /**
     * 新增应用客户端配置
     *
     * @param applicationClientSaveDto 应用客户端配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationClientSaveDTO applicationClientSaveDto) {
        saveCheck(applicationClientSaveDto);
        ApplicationClient applicationClient = convertApplicationClientSaveModel(applicationClientSaveDto);
        Application application = requireApplication(applicationClient.getAppId());
        applicationClient.setTenantId(application.getTenantId());
        Set<String> scopeCodes = resolveAndValidateScopeCodes(applicationClientSaveDto.getScopeCodeList(),
                applicationClientSaveDto.getScopes());
        applicationClient.setScopes(StringUtils.join(scopeCodes, StrPool.SPACE));
        applicationClientAdmissionValidator.validatePersisted(application, applicationClient);
        boolean saved = applicationClientRepository.save(applicationClient);
        if (saved) {
            applicationClientScopeRepository.replaceByAppId(application.getTenantId(), application.getAppId(), scopeCodes);
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param applicationClientSaveDto 应用客户端配置保存Dto
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void saveCheck(ApplicationClientSaveDTO applicationClientSaveDto) {
        normalizeSparkIamClient(applicationClientSaveDto);
    }

    /**
     * 新增模型转换
     *
     * @param applicationClientSaveDto 应用客户端配置保存Dto
     * @return ApplicationClient
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private ApplicationClient convertApplicationClientSaveModel(ApplicationClientSaveDTO applicationClientSaveDto) {
        return ApplicationClientConvert.INSTANCE.convertApplicationClient(applicationClientSaveDto);
    }

    /**
     * 修改应用客户端配置
     *
     * @param applicationClientUpdateDto 应用客户端配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ApplicationClientUpdateDTO applicationClientUpdateDto) {
        updateCheck(applicationClientUpdateDto);
        ApplicationClient existing = applicationClientRepository.getById(applicationClientUpdateDto.getId());
        ArgumentAssert.notNull(existing, "应用客户端配置不存在");
        normalizeSparkIamClient(applicationClientUpdateDto, existing);
        Application application = requireApplication(existing.getAppId());
        Set<String> scopeCodes = resolveAndValidateScopeCodes(applicationClientUpdateDto.getScopeCodeList(),
                applicationClientUpdateDto.getScopes());
        ApplicationClient applicationClient = convertUpdateApplicationClientModel(applicationClientUpdateDto);
        applicationClient.setAppId(existing.getAppId());
        applicationClient.setTenantId(application.getTenantId());
        applicationClient.setScopes(StringUtils.join(scopeCodes, StrPool.SPACE));
        applicationClientAdmissionValidator.validatePersisted(application, mergedClient(existing, applicationClient));
        LambdaUpdateWrapper<ApplicationClient> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(applicationClient, lambdaUpdateWrapper);
        boolean updated = applicationClientRepository.update(applicationClient, lambdaUpdateWrapper);
        if (updated) {
            applicationClientScopeRepository.replaceByAppId(application.getTenantId(), application.getAppId(), scopeCodes);
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param applicationClientUpdateDto 应用客户端配置更新对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void updateCheck(ApplicationClientUpdateDTO applicationClientUpdateDto) {
        ArgumentAssert.notNull(applicationClientUpdateDto.getId(), "应用客户端配置ID不能为空");
        if (applicationClientUpdateDto.getGrantTypeList() != null) {
            applicationClientUpdateDto.setGrantTypes(StringUtils.join(applicationClientUpdateDto.getGrantTypeList(), StrPool.SPACE));
        }
    }

    private void normalizeSparkIamClient(ApplicationClientSaveDTO applicationClientSaveDto) {
        String responseType = responseTypeForGrants(applicationClientSaveDto.getGrantTypes(),
                applicationClientSaveDto.getResponseTypeCode());
        applicationClientSaveDto.setResponseTypeCode(responseType);
        applicationClientSaveDto.setResponseTypes(responseType);
        applicationClientSaveDto.setCodeChallengeMethod(normalizeCodeChallengeMethod(
                applicationClientSaveDto.getEnablePkce(), applicationClientSaveDto.getCodeChallengeMethod()));
    }

    private void normalizeSparkIamClient(ApplicationClientUpdateDTO applicationClientUpdateDto, ApplicationClient existing) {
        String responseType = responseTypeForGrants(
                defaultIfNull(applicationClientUpdateDto.getGrantTypes(), existing.getGrantTypes()),
                defaultIfBlank(applicationClientUpdateDto.getResponseTypeCode(), existing.getResponseTypeCode()));
        applicationClientUpdateDto.setResponseTypeCode(responseType);
        applicationClientUpdateDto.setResponseTypes(responseType);
        applicationClientUpdateDto.setCodeChallengeMethod(normalizeCodeChallengeMethod(
                applicationClientUpdateDto.getEnablePkce(), applicationClientUpdateDto.getCodeChallengeMethod()));
    }

    private String responseTypeForGrants(String grantTypes, String responseTypeCode) {
        if (!splitScopes(grantTypes).contains(OAuth2Grant.AUTHORIZATION_CODE.value())) {
            return StringUtils.EMPTY;
        }
        // 授权码是 SparkIAM 唯一支持的响应类型。历史非授权码客户端 response_type 为空；
        // 后续切换到 authorization_code 时应自动归一为 code，显式传入其它值才拒绝。
        String requestedResponseType = StringUtils.trimToNull(responseTypeCode);
        ArgumentAssert.isTrue(requestedResponseType == null
                        || OAuth2ResponseTypes.CODE.equalsIgnoreCase(requestedResponseType),
                "SparkIAM仅支持授权码响应类型");
        return OAuth2ResponseTypes.CODE;
    }

    private String normalizeCodeChallengeMethod(Boolean enablePkce, String codeChallengeMethod) {
        if (!Boolean.TRUE.equals(enablePkce)) {
            return null;
        }
        String method = StringUtils.defaultIfBlank(codeChallengeMethod, OAuth2PkceMethods.S256);
        ArgumentAssert.isTrue(OAuth2PkceMethods.S256.equalsIgnoreCase(method),
                "SparkIAM仅支持S256 PKCE挑战码方法");
        return OAuth2PkceMethods.S256;
    }

    private Application requireApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用客户端");
        return application;
    }

    /**
     * 解析And校验作用域编码。
     *
     * @param requestedScopeCodes requested作用域编码参数
     * @param legacyScopes        legacy作用域参数
     * @return 结果列表，无匹配记录时为空
     */
    private Set<String> resolveAndValidateScopeCodes(Collection<String> requestedScopeCodes, String legacyScopes) {
        LinkedHashSet<String> scopeCodes = new LinkedHashSet<>();
        Collection<String> source = requestedScopeCodes == null ? splitScopes(legacyScopes) : requestedScopeCodes;
        for (String scopeCode : source) {
            String normalized = StringUtils.trimToNull(scopeCode);
            ArgumentAssert.notNull(normalized, "Scope编码不能为空");
            ArgumentAssert.isTrue(scopeCodes.add(normalized), "Scope编码不能重复: " + normalized);
        }
        if (scopeCodes.isEmpty()) {
            return scopeCodes;
        }
        List<OauthScope> catalogScopes = oauthScopeRepository.listByScopeCodes(scopeCodes);
        Set<String> enabledScopeCodes = catalogScopes.stream()
                .filter(scope -> Boolean.TRUE.equals(scope.getStatus()))
                .map(OauthScope::getScopeCode)
                .collect(Collectors.toSet());
        ArgumentAssert.isTrue(enabledScopeCodes.containsAll(scopeCodes), "Scope不存在或已停用");
        return scopeCodes;
    }

    private List<String> splitScopes(String scopes) {
        if (StringUtils.isBlank(scopes)) {
            return Collections.emptyList();
        }
        return Arrays.asList(StringUtils.split(scopes));
    }

    /**
     * 构建修改条件
     *
     * @param applicationClient 应用客户端配置
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildUpdateWrapper(ApplicationClient applicationClient, LambdaUpdateWrapper<ApplicationClient> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(ApplicationClient::getId, applicationClient.getId());
    }

    private ApplicationClient mergedClient(ApplicationClient existing, ApplicationClient update) {
        ApplicationClient merged = new ApplicationClient();
        merged.setId(existing.getId());
        merged.setTenantId(existing.getTenantId());
        merged.setAppId(existing.getAppId());
        merged.setProtocol(defaultIfNull(update.getProtocol(), existing.getProtocol()));
        merged.setRedirectUri(defaultIfNull(update.getRedirectUri(), existing.getRedirectUri()));
        merged.setLogoutRedirectUri(defaultIfNull(update.getLogoutRedirectUri(), existing.getLogoutRedirectUri()));
        merged.setAvailable(defaultIfNull(update.getAvailable(), existing.getAvailable()));
        merged.setDescription(defaultIfNull(update.getDescription(), existing.getDescription()));
        merged.setScopes(defaultIfNull(update.getScopes(), existing.getScopes()));
        merged.setGrantTypes(defaultIfNull(update.getGrantTypes(), existing.getGrantTypes()));
        merged.setResponseTypeCode(defaultIfNull(update.getResponseTypeCode(), existing.getResponseTypeCode()));
        merged.setResponseTypes(defaultIfNull(update.getResponseTypes(), existing.getResponseTypes()));
        merged.setAutoApprove(defaultIfNull(update.getAutoApprove(), existing.getAutoApprove()));
        merged.setEnablePkce(defaultIfNull(update.getEnablePkce(), existing.getEnablePkce()));
        merged.setCodeChallengeMethod(defaultIfNull(update.getCodeChallengeMethod(), existing.getCodeChallengeMethod()));
        return merged;
    }

    private <T> T defaultIfNull(T value, T fallback) {
        return value == null ? fallback : value;
    }

    private String defaultIfBlank(String value, String fallback) {
        return StringUtils.isBlank(value) ? fallback : value;
    }

    /**
     * 修改模型转换
     *
     * @param applicationClientUpdateDto 应用客户端配置更新对象
     * @return ApplicationClient
     * @author zhouxinlei
     * @since 2024-04-26
     */
    public ApplicationClient convertUpdateApplicationClientModel(ApplicationClientUpdateDTO applicationClientUpdateDto) {
        ArgumentAssert.notNull(applicationClientUpdateDto.getId(), "ID不能为空");
        return ApplicationClientConvert.INSTANCE.convertApplicationClient(applicationClientUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return applicationClientRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param applicationClientDto 应用客户端配置导出DTO
     * @param response             http response
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public void exportData(ApplicationClientDTO applicationClientDto, HttpServletResponse response) {

    }
}
