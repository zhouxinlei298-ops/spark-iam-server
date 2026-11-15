package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 社交用户绑定管理服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class SocialUserBindingAdminService {

    static final String OPERATION_UNBIND = "UNBIND";

    private final SocialUserRepository socialUserRepository;
    private final UserRepository userRepository;
    private final SocialProviderSecretAuditRepository socialProviderSecretAuditRepository;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * 解绑（按主键）。
     *
     * @param bindingId 绑定ID
     */
    public void unbindById(Long bindingId) {
        if (bindingId == null) {
            throw new IllegalArgumentException("绑定 ID 不能为空");
        }
        String tenantId = authenticatedUserContext.requiredTenantId();
        SocialUser binding = socialUserRepository.getById(bindingId);
        if (binding == null || !StringUtils.equals(binding.getTenantId(), tenantId)) {
            throw new IllegalArgumentException("社交绑定不存在");
        }
        unbind(binding);
    }

    /**
     * 当前登录用户解绑自己的社交身份。
     *
     * <p>与 {@link #unbindById(Long)} 共享租户上下文、剩余登录方式和审计保护；
     * 额外要求绑定记录的本地主体就是当前用户，避免自服务接口借用管理端 ID 撤销他人绑定。</p>
     *
     * @param bindingId 社交绑定 ID
     */
    public void unbindOwnById(Long bindingId) {
        if (bindingId == null) {
            throw new IllegalArgumentException("绑定 ID 不能为空");
        }
        Long userId = authenticatedUserContext.requiredUserId();
        String tenantId = authenticatedUserContext.requiredTenantId();
        SocialUser binding = socialUserRepository.getById(bindingId);
        if (binding == null || !StringUtils.equals(binding.getTenantId(), tenantId)
                || !Objects.equals(binding.getBoundUserId(), userId)) {
            throw new IllegalArgumentException("社交绑定不存在");
        }
        unbind(binding);
    }

    private void unbind(SocialUser binding) {
        if (!Boolean.TRUE.equals(binding.getStatus())) {
            // 幂等：已经解绑
            return;
        }
        guardRemainingLoginMethod(binding);
        boolean updated = socialUserRepository.update(new SocialUser()
                        .setStatus(Boolean.FALSE)
                        .setUnboundAt(LocalDateTime.now()),
                new LambdaUpdateWrapper<SocialUser>()
                        .eq(SocialUser::getId, binding.getId())
                        .eq(SocialUser::getStatus, Boolean.TRUE));
        if (!updated) {
            throw new IllegalStateException("解绑失败");
        }
        recordAudit(binding);
    }

    /**
     * 防护Remaining登录Method。
     *
     * @param binding 绑定参数
     */
    private void guardRemainingLoginMethod(SocialUser binding) {
        User user = userRepository.getById(binding.getBoundUserId());
        if (user == null || !Boolean.TRUE.equals(user.getStatus())) {
            throw new IllegalStateException("绑定用户不存在或已禁用");
        }
        if (StringUtils.isNotBlank(user.getPassword())) {
            return;
        }
        long otherActiveBindings = socialUserRepository.count(new LambdaQueryWrapper<SocialUser>()
                .eq(SocialUser::getTenantId, binding.getTenantId())
                .eq(SocialUser::getBoundUserId, binding.getBoundUserId())
                .eq(SocialUser::getStatus, Boolean.TRUE)
                .ne(SocialUser::getId, binding.getId()));
        if (otherActiveBindings <= 0) {
            throw new IllegalStateException("不能解绑用户唯一可用的登录方式");
        }
    }

    private void recordAudit(SocialUser binding) {
        SocialProviderSecretAudit audit = new SocialProviderSecretAudit()
                .setProviderConfigId(binding.getProviderConfigId())
                .setTenantId(binding.getTenantId())
                .setOperatorUserId(authenticatedUserContext.requiredUserId())
                .setOperatorUserName(operatorName())
                .setOperation(OPERATION_UNBIND)
                .setReferenceDigest(referenceDigest(binding.getId()
                        + ":" + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)));
        if (!socialProviderSecretAuditRepository.save(audit)) {
            log.warn("Failed to audit social binding unbind {}", binding.getId());
        }
    }

    private String operatorName() {
        return authenticatedUserContext.operatorName();
    }

    private String referenceDigest(String reference) {
        try {
            byte[] digest = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName())
                    .digest(reference.getBytes(StandardCharsets.UTF_8));
            StringBuilder value = new StringBuilder(digest.length * 2);
            for (byte currentByte : digest) {
                value.append(String.format("%02x", currentByte));
            }
            return value.toString();
        } catch (Exception exception) {
            return "unavailable";
        }
    }
}
