package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.application.convert.ApplicationClientPolicyConvert;
import org.apollo.oauth.administration.application.application.model.ApplicationClientPolicyDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientPolicySaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientPolicyUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientPolicyVO;
import org.apollo.oauth.administration.application.application.service.ApplicationClientPolicyService;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientPolicyRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientPolicy;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 应用客户端策略配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationClientPolicyServiceImpl implements ApplicationClientPolicyService {

    private final ApplicationClientPolicyRepository applicationClientPolicyRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    private final ObjectMapper objectMapper;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @param page:                       分页入参
     * @return Page<ApplicationClientPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public Page<ApplicationClientPolicyVO> page(Page<ApplicationClientPolicy> page, ApplicationClientPolicyDTO applicationClientPolicyDto) {
        queryPageCheck(applicationClientPolicyDto);
        ApplicationClientPolicy applicationClientPolicy = convertPageQueryApplicationClientPolicy(applicationClientPolicyDto);
        QueryWrapper<ApplicationClientPolicy> queryWrapper = new QueryWrapper<>(applicationClientPolicy);
        buildPageQueryWrapper(applicationClientPolicy, queryWrapper);
        Page<ApplicationClientPolicy> applicationClientPolicyPage = applicationClientPolicyRepository.page(page, queryWrapper);
        return assignment(convertApplicationClientPolicyVoPage(applicationClientPolicyPage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryPageCheck(ApplicationClientPolicyDTO applicationClientPolicyDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @return ApplicationClientPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientPolicy convertPageQueryApplicationClientPolicy(ApplicationClientPolicyDTO applicationClientPolicyDto) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicy(applicationClientPolicyDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param applicationClientPolicy: 应用客户端策略配置
     * @param queryWrapper:            查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildPageQueryWrapper(ApplicationClientPolicy applicationClientPolicy, QueryWrapper<ApplicationClientPolicy> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationClientPolicyVoPage: 分页显示VO
     * @return Page<ApplicationClientPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationClientPolicyVO> assignment(Page<ApplicationClientPolicyVO> applicationClientPolicyVoPage) {
        applicationClientPolicyVoPage.getRecords().forEach(applicationClientPolicyVo -> {
        });
        return applicationClientPolicyVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<ApplicationClientPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<ApplicationClientPolicyVO> convertApplicationClientPolicyVoPage(Page<ApplicationClientPolicy> page) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicyVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @return List<ApplicationClientPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public List<ApplicationClientPolicyVO> list(ApplicationClientPolicyDTO applicationClientPolicyDto) {
        queryListCheck(applicationClientPolicyDto);
        ApplicationClientPolicy applicationClientPolicy = convertApplicationClientPolicyListQuery(applicationClientPolicyDto);
        QueryWrapper<ApplicationClientPolicy> queryWrapper = new QueryWrapper<>(applicationClientPolicy);
        buildListQueryWrapper(applicationClientPolicy, queryWrapper);
        List<ApplicationClientPolicy> applicationClientPolicyList = applicationClientPolicyRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationClientPolicyVO> applicationClientPolicyVoList = convertApplicationClientPolicyVoList(applicationClientPolicyList);
        return assignment(applicationClientPolicyVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryListCheck(ApplicationClientPolicyDTO applicationClientPolicyDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationClientPolicyDto: 应用客户端策略配置DTO对象
     * @return Page<ApplicationClientPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientPolicy convertApplicationClientPolicyListQuery(ApplicationClientPolicyDTO applicationClientPolicyDto) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicy(applicationClientPolicyDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param applicationClientPolicy: 应用客户端策略配置
     * @param queryWrapper:            查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildListQueryWrapper(ApplicationClientPolicy applicationClientPolicy, QueryWrapper<ApplicationClientPolicy> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationClientPolicyList: 应用客户端策略配置列表
     * @return List<ApplicationClientPolicyVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public List<ApplicationClientPolicyVO> convertApplicationClientPolicyVoList(List<ApplicationClientPolicy> applicationClientPolicyList) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicyVoList(applicationClientPolicyList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param applicationClientPolicyVoList: 应用客户端策略配置VO列表
     * @return List<ApplicationClientPolicy>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private List<ApplicationClientPolicyVO> assignment(List<ApplicationClientPolicyVO> applicationClientPolicyVoList) {
        applicationClientPolicyVoList.forEach(applicationClientPolicyVo -> {
        });
        return applicationClientPolicyVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return ApplicationClientPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public ApplicationClientPolicyVO getById(Long id) {
        ApplicationClientPolicy applicationClientPolicy = applicationClientPolicyRepository.getById(id);
        ApplicationClientPolicyVO applicationClientPolicyVo = convertApplicationClientPolicyVo(applicationClientPolicy);
        return assignment(applicationClientPolicyVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param applicationClientPolicy: 应用客户端策略配置
     * @return ApplicationClientPolicyVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientPolicyVO convertApplicationClientPolicyVo(ApplicationClientPolicy applicationClientPolicy) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicyVo(applicationClientPolicy);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationClientPolicyVo: 应用客户端策略配置VO
     * @return ApplicationClientPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientPolicyVO assignment(ApplicationClientPolicyVO applicationClientPolicyVo) {
        return applicationClientPolicyVo;
    }

    /**
     * 新增应用客户端策略配置
     *
     * @param applicationClientPolicySaveDto 应用客户端策略配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationClientPolicySaveDTO applicationClientPolicySaveDto) {
        saveCheck(applicationClientPolicySaveDto);
        ApplicationClientPolicy applicationClientPolicy = convertApplicationClientPolicySaveModel(applicationClientPolicySaveDto);
        Application application = requireApplication(applicationClientPolicy.getAppId());
        applicationClientPolicy.setTenantId(application.getTenantId());
        applicationClientAdmissionValidator.validatePersisted(application,
                requireApplicationClient(application.getAppId()), applicationClientPolicy);
        return applicationClientPolicyRepository.save(applicationClientPolicy);
    }

    /**
     * 保存检查
     *
     * @param applicationClientPolicySaveDto: 应用客户端策略配置保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void saveCheck(ApplicationClientPolicySaveDTO applicationClientPolicySaveDto) {
        ArgumentAssert.notNull(applicationClientPolicySaveDto, "客户端策略不能为空");
        requireApplication(applicationClientPolicySaveDto.getAppId());
        ArgumentAssert.isTrue(hasAnyConfiguration(applicationClientPolicySaveDto.getIdTokenSignedResponseAlg(),
                        applicationClientPolicySaveDto.getTokenEndpointAuthSigningAlg(),
                        applicationClientPolicySaveDto.getTokenEndpointAuthMethod(),
                        applicationClientPolicySaveDto.getSubjectType(),
                        applicationClientPolicySaveDto.getSectorIdentifierUri(),
                        applicationClientPolicySaveDto.getJwksUri(),
                        applicationClientPolicySaveDto.getJwks(),
                        applicationClientPolicySaveDto.getDefaultAcrValues(),
                        applicationClientPolicySaveDto.getMinimumAcrValue(),
                        applicationClientPolicySaveDto.getAcrLoaMap()),
                "至少配置一项客户端策略，不允许保存空策略");
        normalizeBlankToNull(applicationClientPolicySaveDto);
        new ApplicationClientPolicyValidator(objectMapper)
                .validate(convertApplicationClientPolicySaveModel(applicationClientPolicySaveDto));
    }

    /**
     * 新增模型转换
     *
     * @param applicationClientPolicySaveDto: 应用客户端策略配置保存Dto
     * @return ApplicationClientPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private ApplicationClientPolicy convertApplicationClientPolicySaveModel(ApplicationClientPolicySaveDTO applicationClientPolicySaveDto) {
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicy(applicationClientPolicySaveDto);
    }

    /**
     * 修改应用客户端策略配置
     *
     * @param applicationClientPolicyUpdateDto 应用客户端策略配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto) {
        updateCheck(applicationClientPolicyUpdateDto);
        ApplicationClientPolicy applicationClientPolicy = convertUpdateApplicationClientPolicyModel(applicationClientPolicyUpdateDto);
        ApplicationClientPolicy existing = applicationClientPolicyRepository.getById(applicationClientPolicy.getId());
        applicationClientPolicy.setAppId(existing.getAppId()).setTenantId(existing.getTenantId());
        Application application = requireApplication(existing.getAppId());
        ApplicationClientPolicy effectivePolicy = mergedPolicy(existing, applicationClientPolicy);
        applicationClientAdmissionValidator.validatePersisted(application,
                requireApplicationClient(application.getAppId()), effectivePolicy);
        LambdaUpdateWrapper<ApplicationClientPolicy> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(applicationClientPolicy, lambdaUpdateWrapper);
        return applicationClientPolicyRepository.update(applicationClientPolicy, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param applicationClientPolicyUpdateDto: 应用客户端策略配置更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void updateCheck(ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto) {
        ArgumentAssert.notNull(applicationClientPolicyUpdateDto, "客户端策略不能为空");
        ArgumentAssert.notNull(applicationClientPolicyUpdateDto.getId(), "ID不能为空");
        ApplicationClientPolicy existing = applicationClientPolicyRepository.getById(applicationClientPolicyUpdateDto.getId());
        ArgumentAssert.notNull(existing, "客户端策略不存在");
        ArgumentAssert.isTrue(StringUtils.isBlank(applicationClientPolicyUpdateDto.getAppId())
                        || StringUtils.equals(existing.getAppId(), applicationClientPolicyUpdateDto.getAppId()),
                "客户端策略不允许变更应用");
        requireApplication(existing.getAppId());
        normalizeBlankToNull(applicationClientPolicyUpdateDto);
        ApplicationClientPolicy candidate = convertUpdateApplicationClientPolicyModel(applicationClientPolicyUpdateDto);
        candidate.setAppId(existing.getAppId()).setTenantId(existing.getTenantId());
        new ApplicationClientPolicyValidator(objectMapper).validate(candidate);
    }

    /**
     * 构建修改条件
     *
     * @param applicationClientPolicy: 应用客户端策略配置
     * @param updateWrapper:           更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildUpdateWrapper(ApplicationClientPolicy applicationClientPolicy, LambdaUpdateWrapper<ApplicationClientPolicy> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(ApplicationClientPolicy::getId, applicationClientPolicy.getId());
    }

    private ApplicationClient requireApplicationClient(String appId) {
        ApplicationClient applicationClient = applicationClientRepository.getByAppId(appId);
        ArgumentAssert.notNull(applicationClient, "应用客户端配置不存在");
        return applicationClient;
    }

    private ApplicationClientPolicy mergedPolicy(ApplicationClientPolicy existing, ApplicationClientPolicy update) {
        ApplicationClientPolicy merged = new ApplicationClientPolicy()
                .setId(existing.getId())
                .setAppId(existing.getAppId())
                .setTenantId(existing.getTenantId())
                .setIdTokenSignedResponseAlg(defaultIfNull(update.getIdTokenSignedResponseAlg(),
                        existing.getIdTokenSignedResponseAlg()))
                .setTokenEndpointAuthSigningAlg(defaultIfNull(update.getTokenEndpointAuthSigningAlg(),
                        existing.getTokenEndpointAuthSigningAlg()))
                .setTokenEndpointAuthMethod(defaultIfNull(update.getTokenEndpointAuthMethod(),
                        existing.getTokenEndpointAuthMethod()))
                .setSubjectType(defaultIfNull(update.getSubjectType(), existing.getSubjectType()))
                .setSectorIdentifierUri(defaultIfNull(update.getSectorIdentifierUri(),
                        existing.getSectorIdentifierUri()))
                .setJwksUri(defaultIfNull(update.getJwksUri(), existing.getJwksUri()))
                .setJwks(defaultIfNull(update.getJwks(), existing.getJwks()))
                .setRequireAuthTime(defaultIfNull(update.getRequireAuthTime(), existing.getRequireAuthTime()))
                .setDefaultMaxAgeSeconds(defaultIfNull(update.getDefaultMaxAgeSeconds(),
                        existing.getDefaultMaxAgeSeconds()))
                .setDefaultAcrValues(defaultIfNull(update.getDefaultAcrValues(),
                        existing.getDefaultAcrValues()))
                .setMinimumAcrValue(defaultIfNull(update.getMinimumAcrValue(),
                        existing.getMinimumAcrValue()))
                .setAcrLoaMap(defaultIfNull(update.getAcrLoaMap(), existing.getAcrLoaMap()));
        return merged;
    }

    private <T> T defaultIfNull(T value, T fallback) {
        return value == null ? fallback : value;
    }

    /**
     * 修改模型转换
     *
     * @param applicationClientPolicyUpdateDto: 应用客户端策略配置更新对象
     * @return ApplicationClientPolicy
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public ApplicationClientPolicy convertUpdateApplicationClientPolicyModel(ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto) {
        ArgumentAssert.notNull(applicationClientPolicyUpdateDto.getId(), "ID不能为空");
        return ApplicationClientPolicyConvert.INSTANCE.convertApplicationClientPolicy(applicationClientPolicyUpdateDto);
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
        ArgumentAssert.notNull(id, "ID不能为空");
        ApplicationClientPolicy existing = applicationClientPolicyRepository.getById(id);
        ArgumentAssert.notNull(existing, "客户端策略不存在");
        requireApplication(existing.getAppId());
        return applicationClientPolicyRepository.removeById(id);
    }

    private Application requireApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用客户端策略");
        return application;
    }

    /**
     * 至少配置一项实质策略字段，避免写入全空记录。
     */
    private boolean hasAnyConfiguration(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把空白字符串归一化为 null，避免数据库存入空串。
     */
    private void normalizeBlankToNull(ApplicationClientPolicySaveDTO dto) {
        dto.setIdTokenSignedResponseAlg(StringUtils.trimToNull(dto.getIdTokenSignedResponseAlg()));
        dto.setTokenEndpointAuthSigningAlg(StringUtils.trimToNull(dto.getTokenEndpointAuthSigningAlg()));
        dto.setTokenEndpointAuthMethod(StringUtils.trimToNull(dto.getTokenEndpointAuthMethod()));
        dto.setSubjectType(StringUtils.trimToNull(dto.getSubjectType()));
        dto.setSectorIdentifierUri(StringUtils.trimToNull(dto.getSectorIdentifierUri()));
        dto.setJwksUri(StringUtils.trimToNull(dto.getJwksUri()));
        dto.setJwks(StringUtils.trimToNull(dto.getJwks()));
        dto.setDefaultAcrValues(StringUtils.trimToNull(dto.getDefaultAcrValues()));
        dto.setMinimumAcrValue(StringUtils.trimToNull(dto.getMinimumAcrValue()));
        dto.setAcrLoaMap(StringUtils.trimToNull(dto.getAcrLoaMap()));
    }

    /**
     * 把空白字符串归一化为 null，避免数据库存入空串。
     */
    private void normalizeBlankToNull(ApplicationClientPolicyUpdateDTO dto) {
        dto.setIdTokenSignedResponseAlg(StringUtils.trimToNull(dto.getIdTokenSignedResponseAlg()));
        dto.setTokenEndpointAuthSigningAlg(StringUtils.trimToNull(dto.getTokenEndpointAuthSigningAlg()));
        dto.setTokenEndpointAuthMethod(StringUtils.trimToNull(dto.getTokenEndpointAuthMethod()));
        dto.setSubjectType(StringUtils.trimToNull(dto.getSubjectType()));
        dto.setSectorIdentifierUri(StringUtils.trimToNull(dto.getSectorIdentifierUri()));
        dto.setJwksUri(StringUtils.trimToNull(dto.getJwksUri()));
        dto.setJwks(StringUtils.trimToNull(dto.getJwks()));
        dto.setDefaultAcrValues(StringUtils.trimToNull(dto.getDefaultAcrValues()));
        dto.setMinimumAcrValue(StringUtils.trimToNull(dto.getMinimumAcrValue()));
        dto.setAcrLoaMap(StringUtils.trimToNull(dto.getAcrLoaMap()));
    }
}
