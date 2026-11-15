package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialUserBindingVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialSubjectEncryptionService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Desensitised standard social binding query for the admin "社交绑定" page.
 *
 * <p>The tenant scope is resolved from the authenticated admin session; a blank tenant resolves to an
 * empty page. Every row strips {@code provider_subject_ciphertext}, {@code profile_snapshot},
 * {@code additional}, the HMAC digest and full email/phone; the external subject is shown only as a
 * short masked suffix derived from the decrypted value.</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class SocialUserBindingQueryService {

    private final SocialUserRepository socialUserRepository;
    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final SocialSubjectEncryptionService socialSubjectEncryptionService;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页。
     *
     * @param page             分页参数
     * @param providerConfigId 提供方配置ID
     * @param boundUserId      bound用户ID
     * @param providerCode     提供方编码参数
     * @param status           状态
     * @return 分页结果
     */
    public Page<SocialUserBindingVO> page(Page<SocialUser> page, Long providerConfigId, Long boundUserId,
                                          String providerCode, Boolean status) {
        return page(page, providerConfigId, boundUserId, providerCode, status, null, null);
    }

    /**
     * 分页。
     *
     * @param page             分页参数
     * @param providerConfigId 提供方配置ID
     * @param boundUserId      bound用户ID
     * @param providerCode     提供方编码参数
     * @param status           状态
     * @param boundFrom        bound从参数
     * @param boundTo          boundTo参数
     * @return 分页结果
     */
    public Page<SocialUserBindingVO> page(Page<SocialUser> page, Long providerConfigId, Long boundUserId,
                                          String providerCode, Boolean status, LocalDateTime boundFrom,
                                          LocalDateTime boundTo) {
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            return new Page<>(page.getCurrent(), page.getSize());
        }
        LambdaQueryWrapper<SocialUser> wrapper = new LambdaQueryWrapper<SocialUser>()
                .eq(SocialUser::getTenantId, tenantId)
                .eq(providerConfigId != null, SocialUser::getProviderConfigId, providerConfigId)
                .eq(boundUserId != null, SocialUser::getBoundUserId, boundUserId)
                .eq(StringUtils.isNotBlank(providerCode), SocialUser::getProviderCode, providerCode)
                .eq(status != null, SocialUser::getStatus, status)
                .ge(boundFrom != null, SocialUser::getBoundAt, boundFrom)
                .le(boundTo != null, SocialUser::getBoundAt, boundTo)
                .orderByDesc(SocialUser::getBoundAt);
        Page<SocialUser> socialUserPage = socialUserRepository.page(page, wrapper);
        return desensitise(socialUserPage);
    }

    /**
     * 查询当前用户在登录租户内的有效社交绑定。
     *
     * <p>自服务查询使用显式租户与用户过滤，并复用管理端同一套脱敏规则；不返回外部主体密文、
     * HMAC、profile 快照和附加资料。</p>
     *
     * @return 脱敏绑定列表
     */
    public List<SocialUserBindingVO> listActiveForCurrentUser() {
        String tenantId = authenticatedUserContext.requiredTenantId();
        Long userId = authenticatedUserContext.requiredUserId();
        List<SocialUser> records = socialUserRepository.list(new LambdaQueryWrapper<SocialUser>()
                .eq(SocialUser::getTenantId, tenantId)
                .eq(SocialUser::getBoundUserId, userId)
                .eq(SocialUser::getStatus, Boolean.TRUE)
                .orderByDesc(SocialUser::getBoundAt)
                .orderByDesc(SocialUser::getId));
        Map<Long, String> publicIdByConfig = publicIdByConfig(records);
        return records.stream()
                .map(record -> toVo(record, publicIdByConfig.getOrDefault(record.getProviderConfigId(), null)))
                .collect(Collectors.toList());
    }

    private Page<SocialUserBindingVO> desensitise(Page<SocialUser> socialUserPage) {
        List<SocialUser> records = socialUserPage.getRecords();
        Map<Long, String> publicIdByConfig = publicIdByConfig(records);
        List<SocialUserBindingVO> rows = records.stream()
                .map(socialUser -> toVo(socialUser, publicIdByConfig.getOrDefault(socialUser.getProviderConfigId(), null)))
                .collect(Collectors.toList());
        Page<SocialUserBindingVO> result = new Page<>(socialUserPage.getCurrent(), socialUserPage.getSize(),
                socialUserPage.getTotal());
        result.setRecords(rows);
        return result;
    }

    private Map<Long, String> publicIdByConfig(List<SocialUser> records) {
        if (records.isEmpty()) {
            return new HashMap<>();
        }
        List<Long> configIds = records.stream().map(SocialUser::getProviderConfigId).distinct()
                .collect(Collectors.toList());
        return socialProviderConfigRepository.listByIds(configIds).stream()
                .collect(Collectors.toMap(SocialProviderConfig::getId, SocialProviderConfig::getPublicId));
    }

    private SocialUserBindingVO toVo(SocialUser socialUser, String providerConfigPublicId) {
        return new SocialUserBindingVO()
                .setId(socialUser.getId())
                .setTenantId(socialUser.getTenantId())
                .setProviderCode(socialUser.getProviderCode())
                .setProviderConfigPublicId(providerConfigPublicId)
                .setBoundUserId(socialUser.getBoundUserId())
                .setDisplayName(socialUser.getNickName())
                .setAvatar(socialUser.getAvatar())
                .setProviderSubjectMasked(maskedSubject(socialUser.getProviderSubjectCiphertext()))
                .setStatus(socialUser.getStatus())
                .setBoundAt(socialUser.getBoundAt())
                .setProfileUpdatedAt(socialUser.getProfileUpdatedAt());
    }

    private String maskedSubject(String ciphertext) {
        if (StringUtils.isBlank(ciphertext)) {
            return "***";
        }
        try {
            String subject = socialSubjectEncryptionService.decrypt(ciphertext);
            if (StringUtils.isBlank(subject) || subject.length() <= 4) {
                return "***";
            }
            return "****" + subject.substring(subject.length() - 4);
        } catch (RuntimeException exception) {
            return "***";
        }
    }
}
