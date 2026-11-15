package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.convert.ClientAuthAttemptConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptVO;
import com.github.sparkzxl.oauth.administration.authentication.application.port.ApplicationTenantQueryPort;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.ClientAuthAttemptRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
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
    private final ApplicationTenantQueryPort applicationRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * ClientAuthAttemptServiceImpl构造器。
     *
     * @param attemptRepository     尝试Repository参数
     * @param applicationRepository 应用Repository参数
     * @param currentTenantProvider 当前租户提供方参数
     */
    public ClientAuthAttemptServiceImpl(ClientAuthAttemptRepository attemptRepository,
                                        ApplicationTenantQueryPort applicationRepository,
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
        String applicationTenantId = applicationRepository.findTenantId(request.getAppId());
        ArgumentAssert.notNull(applicationTenantId, "应用不存在");
        ArgumentAssert.isTrue(tenantId.equals(applicationTenantId), "无权查看其他租户的认证尝试记录");
        Page<ClientAuthAttempt> result = attemptRepository.page(page, new LambdaQueryWrapper<ClientAuthAttempt>()
                .eq(ClientAuthAttempt::getTenantId, tenantId)
                .eq(ClientAuthAttempt::getAppId, request.getAppId())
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
