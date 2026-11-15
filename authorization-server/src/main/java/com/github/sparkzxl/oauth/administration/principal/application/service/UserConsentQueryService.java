package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserConsentVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserConsentRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserConsent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户同意查询服务。
 *
 * @author zhouxinlei
 * @since 2026-08-29
 */
@Service
@RequiredArgsConstructor
public class UserConsentQueryService {

    private final UserConsentRepository userConsentRepository;

    /**
     * 查询租户And用户列表。
     *
     * @param tenantId 租户ID
     * @param userId   用户ID
     * @return 结果列表，无匹配记录时为空
     */
    @Transactional(readOnly = true)
    public List<UserConsentVO> listByTenantAndUser(String tenantId, Long userId) {
        if (tenantId == null || tenantId.trim().isEmpty() || userId == null) {
            return Collections.emptyList();
        }
        return userConsentRepository.list(new LambdaQueryWrapper<UserConsent>()
                        .eq(UserConsent::getTenantId, tenantId)
                        .eq(UserConsent::getUserId, userId)
                        .orderByDesc(UserConsent::getAcceptedAt)
                        .orderByDesc(UserConsent::getId))
                .stream()
                .map(this::toView)
                .collect(Collectors.toList());
    }

    private UserConsentVO toView(UserConsent consent) {
        return new UserConsentVO()
                .setId(consent.getId())
                .setTenantId(consent.getTenantId())
                .setUserId(consent.getUserId())
                .setTermsVersion(consent.getTermsVersion())
                .setAcceptedAt(consent.getAcceptedAt());
    }
}
