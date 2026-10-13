package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.application.convert.ClientAuthAttemptConvert;
import org.apollo.oauth.administration.application.application.model.ClientAuthAttemptDTO;
import org.apollo.oauth.administration.application.application.model.ClientAuthAttemptVO;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.domain.repository.ClientAuthAttemptRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ClientAuthAttempt;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
import org.springframework.stereotype.Service;

/**
 * 当前租户按应用查看客户端认证和资源拥有者凭据认证的审计记录。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Service
public class ClientAuthAttemptServiceImpl implements ClientAuthAttemptService {

    private final ClientAuthAttemptRepository attemptRepository;
    private final ApplicationRepository applicationRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * ClientAuthAttemptServiceImpl构造器。
     *
     * @param attemptRepository     尝试Repository参数
     * @param applicationRepository 应用Repository参数
     * @param currentTenantProvider 当前租户提供方参数
     */
    public ClientAuthAttemptServiceImpl(ClientAuthAttemptRepository attemptRepository,
                                        ApplicationRepository applicationRepository,
                                        CurrentTenantProvider currentTenantProvider) {
        this.attemptRepository = attemptRepository;
        this.applicationRepository = applicationRepository;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ClientAuthAttemptVO> page(Page<ClientAuthAttempt> page, ClientAuthAttemptDTO request) {
        ArgumentAssert.notNull(request, "认证尝试查询条件不能为空");
        ArgumentAssert.notBlank(request.getAppId(), "应用ID不能为空");
        validateIdentifierType(request.getIdentifierType());
        validateAttemptType(request.getAttemptType());
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notBlank(tenantId, "租户上下文不能为空");
        Application application = applicationRepository.getByAppId(request.getAppId());
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.isTrue(tenantId.equals(application.getTenantId()), "无权查看其他租户的认证尝试记录");
        Page<ClientAuthAttempt> result = attemptRepository.page(page, new LambdaQueryWrapper<ClientAuthAttempt>()
                .eq(ClientAuthAttempt::getTenantId, tenantId)
                .eq(ClientAuthAttempt::getAppId, application.getAppId())
                .eq(StringUtils.isNotBlank(request.getIdentifierType()), ClientAuthAttempt::getIdentifierType,
                        request.getIdentifierType())
                .eq(StringUtils.isNotBlank(request.getAttemptType()), ClientAuthAttempt::getAttemptType,
                        request.getAttemptType())
                .eq(request.getSuccess() != null, ClientAuthAttempt::getSuccess, request.getSuccess())
                .orderByDesc(ClientAuthAttempt::getOccurredAt));
        return ClientAuthAttemptConvert.INSTANCE.convertClientAuthAttemptVoPage(result);
    }

    private void validateIdentifierType(String code) {
        if (StringUtils.isBlank(code)) {
            return;
        }
        if (ClientAuthAttemptIdentifierTypeEnum.fromCode(code) == null) {
            throw new IllegalArgumentException("标识类型编码不受支持: " + code);
        }
    }

    private void validateAttemptType(String code) {
        if (StringUtils.isBlank(code)) {
            return;
        }
        if (ClientAuthAttemptTypeEnum.fromCode(code) == null) {
            throw new IllegalArgumentException("尝试类型编码不受支持: " + code);
        }
    }
}
