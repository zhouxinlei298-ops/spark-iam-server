package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationPort;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationCommand;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialRegisteredUserSnapshot;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import org.springframework.stereotype.Component;

/**
 * 用户领域负责社交注册实体、随机凭据与受保护持久化。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SocialUserRegistrationAdapter implements SocialUserRegistrationPort {
    private final UserRepository userRepository;
    private final UserCenterProtectionOperations userCenterProtectionOperations;

    @Override
    public SocialRegisteredUserSnapshot register(SocialUserRegistrationCommand command) {
        String username = command.getUsername();
        User user = new User()
                .setId(IdUtil.getSnowflakeNextId())
                .setUsername(username)
                .setUserCode(IdUtil.fastSimpleUUID())
                .setName(StringUtils.isNotBlank(command.getDisplayName()) ? command.getDisplayName() : username)
                .setRbacModel(command.getRbacModel())
                .setNickname(command.getDisplayName())
                .setPassword(PasswordUtils.encodePassword(IdUtil.fastSimpleUUID()))
                .setEmail(nonBlank(command.getEmail()))
                .setPhoneNumber(nonBlank(command.getPhoneNumber()))
                .setAvatar(command.getAvatarUrl())
                .setTenantId(command.getTenantId())
                .setStatus(Boolean.TRUE)
                .setUserType(command.getUserType());
        try {
            userCenterProtectionOperations.save(user, command.getTenantId(), user.getId(), writePlan -> {
                if (!userRepository.save(user)) {
                    throw new IllegalStateException("Auto-registered social user could not be saved");
                }
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            log.error("Failed to persist auto-registered social user: username={}, tenantId={}",
                    username, command.getTenantId(), e);
            throw new IllegalStateException(String.format(
                    "Failed to persist auto-registered social user: username=%s, tenantId=%s",
                    username, command.getTenantId()), e);
        }
        return SocialRegisteredUserSnapshot.builder().id(user.getId()).username(user.getUsername())
                .nickname(user.getNickname()).email(user.getEmail()).tenantId(user.getTenantId()).build();
    }

    private String nonBlank(String value) {
        return StringUtils.isNotBlank(value) ? value : null;
    }
}
