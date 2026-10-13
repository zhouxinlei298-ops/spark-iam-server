package org.apollo.oauth.administration.sociallogin.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.RequestContextScope;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderConfigRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProvider;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProviderConfig;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialUser;
import org.apollo.protection.sdk.projection.ProtectedFieldProjection;
import org.apollo.protection.sdk.projection.ProtectedFieldValueStore;
import org.apollo.protection.sdk.write.ProtectedEntityWritePlan;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 社交用户绑定服务：查询、绑定、首次绑定和解绑。
 *
 * <p>统一管理 {@code sys_social_user} 的读写操作。绑定查询按提供者配置 ID、上游主体 HMAC
 * 和租户定位；绑定写入通过数据库唯一约束 {@code (provider_config_id, provider_subject_hmac)}
 * 保证一个外部身份最多绑定一个本地用户，并发冲突以 {@link DuplicateKeyException} 暴露给
 * 调用方，使其重新读取赢家主体而非覆盖。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialUserBindingService {

    private final SocialUserRepository socialUserRepository;
    private final SocialProviderRepository socialProviderRepository;
    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final SocialSubjectHmacService socialSubjectHmacService;
    private final SocialSubjectEncryptionService socialSubjectEncryptionService;
    private final ProtectionTransactionOperations protectionTransactionOperations;
    private final ProtectedFieldValueStore protectedFieldValueStore;
    private final SocialUserProfileSnapshotFactory profileSnapshotFactory;
    private final RequestContextScope requestContextScope;

    /**
     * 查询社交身份当前绑定的本地主体。
     *
     * @param providerConfigId 提供者配置 ID
     * @param providerUserId   上游用户标识
     * @param tenantId         租户标识
     * @return 已绑定的本地主体 ID；未绑定时为空
     */
    public Optional<Long> findBoundSubject(Long providerConfigId, String providerUserId, String tenantId) {
        if (providerConfigId == null || StringUtils.isBlank(providerUserId) || StringUtils.isBlank(tenantId)) {
            return Optional.empty();
        }
        String digest = socialSubjectHmacService.digest(providerUserId);
        SocialUser socialUser = socialUserRepository.getOne(new LambdaQueryWrapper<SocialUser>()
                .eq(SocialUser::getProviderConfigId, providerConfigId)
                .eq(SocialUser::getProviderSubjectHmac, digest)
                .eq(SocialUser::getTenantId, tenantId)
                .eq(SocialUser::getStatus, Boolean.TRUE)
                .orderByAsc(SocialUser::getId)
                .last("LIMIT 1"));
        if (socialUser == null || socialUser.getBoundUserId() == null
                || !Boolean.TRUE.equals(socialUser.getStatus())) {
            return Optional.empty();
        }
        return Optional.of(socialUser.getBoundUserId());
    }

    /**
     * 绑定社交身份到本地用户。
     *
     * @param providerConfigId 提供者配置 ID
     * @param tenantId         租户标识
     * @param profile          提供者资料
     * @param boundUserId      本地用户 ID
     * @return 新建的绑定记录 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long bind(Long providerConfigId, String tenantId, SocialUserProfile profile, Long boundUserId) {
        if (providerConfigId == null || StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("Provider configuration id and tenant id are required");
        }
        if (profile == null || StringUtils.isBlank(profile.providerUserId()) || boundUserId == null) {
            throw new IllegalArgumentException("Provider profile and bound user id are required");
        }
        SocialProviderConfig configuration = socialProviderConfigRepository.getById(providerConfigId);
        if (configuration == null || configuration.getId() == null
                || !StringUtils.equals(configuration.getTenantId(), tenantId)) {
            throw new IllegalStateException("Enabled social provider configuration is unavailable");
        }
        SocialProvider provider = socialProviderRepository.getById(configuration.getProviderId());
        if (provider == null || !Boolean.TRUE.equals(provider.getStatus())) {
            throw new IllegalStateException("Social provider is unavailable");
        }
        SocialUserProfileSnapshotFactory.SocialUserProfileSnapshot snapshot = profileSnapshotFactory.create(profile);
        SocialUser socialUser = new SocialUser()
                .setId(IdUtil.getSnowflakeNextId())
                .setTenantId(tenantId)
                .setProviderConfigId(providerConfigId)
                .setProviderCode(provider.getProviderCode())
                .setProviderSubjectHmac(socialSubjectHmacService.digest(profile.providerUserId()))
                .setSubjectHmacKeyVersion(socialSubjectHmacService.currentKeyVersion())
                .setProviderSubjectCiphertext(socialSubjectEncryptionService.encrypt(profile.providerUserId()))
                .setBoundUserId(boundUserId)
                .setStatus(Boolean.TRUE)
                .setUserName(profile.username())
                .setNickName(profile.displayName())
                .setMobile(nonBlank(profile.phoneNumber()))
                .setGender(snapshot.gender())
                .setAvatar(profile.avatarUrl())
                .setLocation(snapshot.location())
                .setEmail(nonBlank(profile.email()))
                .setProfileSchemaVersion(snapshot.profileSchemaVersion())
                .setProfileSnapshot(snapshot.profileSnapshot())
                .setAdditional(snapshot.additional())
                .setBoundAt(LocalDateTime.now());
        try {
            requestContextScope.markAsSystemActor();
            protectionTransactionOperations.save(socialUser, tenantId, socialUser.getId(), command -> {
                if (!socialUserRepository.save(socialUser)) {
                    throw new IllegalStateException("Social identity binding could not be saved");
                }
                return Boolean.TRUE;
            });
        } catch (DuplicateKeyException exception) {
            throw new IllegalStateException("Social identity is already bound to another local user", exception);
        }
        log.info("Bound social identity {} to local user {} under configuration {}",
                socialUser.getId(), boundUserId, providerConfigId);
        return socialUser.getId();
    }

    /**
     * 幂等保存绑定并刷新资料：已存在绑定且指向同一本地主体时更新资料字段，
     * 不存在时创建新绑定。
     *
     * @param providerConfigId 提供者配置 ID
     * @param tenantId         租户标识
     * @param identity         社交身份键
     * @param profile          上游资料
     * @param boundUserId      用户iD
     */
    @Transactional(rollbackFor = Exception.class)
    public void bindOrUpdate(Long providerConfigId, String tenantId,
                             SocialIdentity identity,
                             SocialUserProfile profile, Long boundUserId) {
        if (providerConfigId == null || StringUtils.isBlank(tenantId)
                || identity == null || boundUserId == null) {
            throw new IllegalArgumentException("Provider config, tenant, identity and bound user are required");
        }
        String digest = socialSubjectHmacService.digest(identity.providerUserId());
        SocialUser existing = socialUserRepository.getOne(new LambdaQueryWrapper<SocialUser>()
                .eq(SocialUser::getProviderConfigId, providerConfigId)
                .eq(SocialUser::getProviderSubjectHmac, digest)
                .eq(SocialUser::getTenantId, tenantId)
                .eq(SocialUser::getStatus, Boolean.TRUE)
                .orderByAsc(SocialUser::getId)
                .last("LIMIT 1"));
        if (existing != null && existing.getBoundUserId() != null
                && existing.getBoundUserId().equals(boundUserId)) {
            refreshProfile(existing, profile);
            return;
        }
        if (existing != null && !boundUserId.equals(existing.getBoundUserId())) {
            throw new IllegalStateException(
                    "Social identity is already bound to another local user");
        }
        bind(providerConfigId, tenantId, profile, boundUserId);
    }

    /**
     * 首次绑定：当社交身份尚无绑定时创建绑定。
     *
     * <p>自动注册流程使用此方法写入绑定。并发情况下另一请求抢先绑定时抛出
     * {@link IllegalStateException}（源自唯一约束冲突），调用方据此重新读取赢家主体。</p>
     *
     * @param providerConfigId 提供方配置ID
     * @param tenantId         租户ID
     * @param identity         身份参数
     * @param boundUserId      bound用户ID
     * @return 受影响行数
     */
    @Transactional(rollbackFor = Exception.class)
    public Long bindFirst(Long providerConfigId, String tenantId,
                          com.github.sparkzxl.iam.social.profile.SocialIdentity identity, Long boundUserId) {
        SocialUserProfile profile = new SocialUserProfile(identity.providerId(), identity.providerUserId(),
                null, null, identity.email(), null, identity.unionId(), identity.phoneNumber(),
                identity.attributes());
        return bind(providerConfigId, tenantId, profile, boundUserId);
    }

    /**
     * 解绑。
     *
     * @param providerConfigId 提供方配置ID
     * @param providerUserId   提供方用户ID
     * @param tenantId         租户ID
     * @param boundUserId      bound用户ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unbind(Long providerConfigId, String providerUserId, String tenantId, Long boundUserId) {
        if (providerConfigId == null || StringUtils.isBlank(providerUserId)
                || StringUtils.isBlank(tenantId) || boundUserId == null) {
            throw new IllegalArgumentException("Provider configuration, subject, tenant and bound user are required");
        }
        String digest = socialSubjectHmacService.digest(providerUserId);
        return socialUserRepository.update(new SocialUser()
                        .setStatus(Boolean.FALSE)
                        .setUnboundAt(LocalDateTime.now()),
                new LambdaUpdateWrapper<SocialUser>()
                        .eq(SocialUser::getProviderConfigId, providerConfigId)
                        .eq(SocialUser::getProviderSubjectHmac, digest)
                        .eq(SocialUser::getTenantId, tenantId)
                        .eq(SocialUser::getBoundUserId, boundUserId)
                        .eq(SocialUser::getStatus, Boolean.TRUE));
    }

    private void refreshProfile(SocialUser socialUser, SocialUserProfile profile) {
        SocialUserProfileSnapshotFactory.SocialUserProfileSnapshot snapshot = profileSnapshotFactory.create(profile);
        socialUser.setUserName(profile.username())
                .setNickName(profile.displayName())
                .setMobile(nonBlank(profile.phoneNumber()))
                .setGender(snapshot.gender())
                .setAvatar(profile.avatarUrl())
                .setLocation(snapshot.location())
                .setEmail(nonBlank(profile.email()))
                .setProfileSchemaVersion(snapshot.profileSchemaVersion())
                .setProfileSnapshot(snapshot.profileSnapshot())
                .setAdditional(snapshot.additional())
                .setProfileUpdatedAt(LocalDateTime.now());
        Set<String> clearFieldCodes = clearFieldCodes(profile);
        if (requiresProjectionBootstrap(socialUser, profile)) {
            bootstrapProtectedProfile(socialUser, clearFieldCodes);
            return;
        }
        protectionTransactionOperations.update(socialUser, socialUser.getTenantId(), socialUser.getId(), clearFieldCodes,
                command -> {
                    updateProfile(socialUser, command.getWritePlan());
                    return Boolean.TRUE;
                });
    }

    /**
     * 将旧版仅保存展示掩码的社交资料升级为数据保护投影。
     *
     * <p>旧记录没有 projection，不能走 update 的掩码回传校验；本次从上游重新取得的原始资料
     * 作为新的受保护写入处理。没有重新取得的字段按显式清空处理，不会把旧掩码误当作明文。</p>
     */
    private void bootstrapProtectedProfile(SocialUser socialUser, Set<String> clearFieldCodes) {
        protectionTransactionOperations.save(socialUser, socialUser.getTenantId(), socialUser.getId(), command -> {
            updateBootstrappedProfile(socialUser, clearFieldCodes);
            return Boolean.TRUE;
        });
        if (!clearFieldCodes.isEmpty()) {
            protectedFieldValueStore.delete(socialUser.getTenantId(), ProtectionOwnerType.SOCIAL_USER.getCode(),
                    socialUser.getId(), clearFieldCodes);
        }
    }

    private boolean requiresProjectionBootstrap(SocialUser socialUser, SocialUserProfile profile) {
        List<ProtectedFieldProjection> projections = protectedFieldValueStore.find(socialUser.getTenantId(),
                ProtectionOwnerType.SOCIAL_USER.getCode(), socialUser.getId());
        Set<String> fieldCodes = projections.stream().map(ProtectedFieldProjection::getFieldCode)
                .collect(Collectors.toSet());
        return StringUtils.isNotBlank(profile.phoneNumber())
                && !fieldCodes.contains(ProtectedFieldCode.SOCIAL_USER_MOBILE)
                || StringUtils.isNotBlank(profile.email())
                && !fieldCodes.contains(ProtectedFieldCode.SOCIAL_USER_EMAIL);
    }

    private void updateBootstrappedProfile(SocialUser socialUser, Set<String> clearFieldCodes) {
        boolean updated = socialUserRepository.update(new SocialUser()
                        .setUserName(socialUser.getUserName())
                        .setNickName(socialUser.getNickName())
                        .setGender(socialUser.getGender())
                        .setAvatar(socialUser.getAvatar())
                        .setLocation(socialUser.getLocation())
                        .setProfileSchemaVersion(socialUser.getProfileSchemaVersion())
                        .setProfileSnapshot(socialUser.getProfileSnapshot())
                        .setAdditional(socialUser.getAdditional())
                        .setProfileUpdatedAt(socialUser.getProfileUpdatedAt()),
                new LambdaUpdateWrapper<SocialUser>()
                        .eq(SocialUser::getId, socialUser.getId())
                        .set(socialUser.getGender() == null, SocialUser::getGender, null)
                        .set(socialUser.getLocation() == null, SocialUser::getLocation, null)
                        .set(socialUser.getAdditional() == null, SocialUser::getAdditional, null)
                        .set(StringUtils.isNotBlank(socialUser.getMobile()), SocialUser::getMobile, socialUser.getMobile())
                        .set(clearFieldCodes.contains(ProtectedFieldCode.SOCIAL_USER_MOBILE), SocialUser::getMobile, null)
                        .set(StringUtils.isNotBlank(socialUser.getEmail()), SocialUser::getEmail, socialUser.getEmail())
                        .set(clearFieldCodes.contains(ProtectedFieldCode.SOCIAL_USER_EMAIL), SocialUser::getEmail, null));
        if (!updated) {
            throw new IllegalStateException("Social identity profile could not be refreshed");
        }
    }

    private void updateProfile(SocialUser socialUser, ProtectedEntityWritePlan plan) {
        boolean updated = socialUserRepository.update(new SocialUser()
                        .setUserName(socialUser.getUserName())
                        .setNickName(socialUser.getNickName())
                        .setGender(socialUser.getGender())
                        .setAvatar(socialUser.getAvatar())
                        .setLocation(socialUser.getLocation())
                        .setProfileSchemaVersion(socialUser.getProfileSchemaVersion())
                        .setProfileSnapshot(socialUser.getProfileSnapshot())
                        .setAdditional(socialUser.getAdditional())
                        .setProfileUpdatedAt(socialUser.getProfileUpdatedAt()),
                new LambdaUpdateWrapper<SocialUser>()
                        .eq(SocialUser::getId, socialUser.getId())
                        .set(socialUser.getGender() == null, SocialUser::getGender, null)
                        .set(socialUser.getLocation() == null, SocialUser::getLocation, null)
                        .set(socialUser.getAdditional() == null, SocialUser::getAdditional, null)
                        .set(plan.shouldWrite(ProtectedFieldCode.SOCIAL_USER_MOBILE), SocialUser::getMobile,
                                socialUser.getMobile())
                        .set(plan.shouldClear(ProtectedFieldCode.SOCIAL_USER_MOBILE), SocialUser::getMobile, null)
                        .set(plan.shouldWrite(ProtectedFieldCode.SOCIAL_USER_EMAIL), SocialUser::getEmail,
                                socialUser.getEmail())
                        .set(plan.shouldClear(ProtectedFieldCode.SOCIAL_USER_EMAIL), SocialUser::getEmail, null));
        if (!updated) {
            throw new IllegalStateException("Social identity profile could not be refreshed");
        }
    }

    private Set<String> clearFieldCodes(SocialUserProfile profile) {
        Set<String> fields = new HashSet<>();
        if (StringUtils.isBlank(profile.phoneNumber())) {
            fields.add(ProtectedFieldCode.SOCIAL_USER_MOBILE);
        }
        if (StringUtils.isBlank(profile.email())) {
            fields.add(ProtectedFieldCode.SOCIAL_USER_EMAIL);
        }
        return fields.isEmpty() ? Collections.emptySet() : fields;
    }

    private String nonBlank(String value) {
        return StringUtils.isNotBlank(value) ? value : null;
    }
}
