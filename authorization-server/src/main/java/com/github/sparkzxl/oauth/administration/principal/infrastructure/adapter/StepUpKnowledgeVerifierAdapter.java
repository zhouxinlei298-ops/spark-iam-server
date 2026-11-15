package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Objects;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier;
import org.springframework.stereotype.Component;

/**
 * 步进知识因子校验适配器（0013 方案 §3.5）：principal 域实现 authorization 域端口。
 *
 * <p>按主体数字用户 id + 归属租户查 {@code sys_user}，校验账号状态（启用）后以与登录
 * 同源的 BCrypt 匹配密码。用户不存在 / 哈希为空（无密码账号）/ 禁用一律
 * {@code ACCOUNT_UNAVAILABLE} fail-closed 且不计尝试次数；登录侧账户锁定不联动（D2）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
@Component
public class StepUpKnowledgeVerifierAdapter implements StepUpKnowledgeVerifier {

    private final UserRepository userRepository;

    /**
     * StepUpKnowledgeVerifierAdapter构造器。
     *
     * @param userRepository 用户Repository参数
     */
    public StepUpKnowledgeVerifierAdapter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public KnowledgeVerificationResult verify(String homeTenantId, long userId, String rawPassword) {
        User user = userRepository.getByIdIgnoreTenant(userId);
        // 账号状态校验先于密码匹配：不存在/非归属租户/禁用/无密码哈希都不可完成知识步，
        // 且不计尝试次数（状态问题重试无意义）。
        if (user == null || !Objects.equals(homeTenantId, user.getTenantId())
                || !Boolean.TRUE.equals(user.getStatus())) {
            return KnowledgeVerificationResult.ACCOUNT_UNAVAILABLE;
        }
        String passwordHash = user.getPassword();
        if (passwordHash == null || passwordHash.trim().isEmpty()) {
            return KnowledgeVerificationResult.ACCOUNT_UNAVAILABLE;
        }
        return PasswordUtils.verifyPassword(rawPassword, passwordHash)
                ? KnowledgeVerificationResult.VERIFIED
                : KnowledgeVerificationResult.INVALID_CREDENTIAL;
    }
}
