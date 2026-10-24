package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.principal.domain.repository.PasswordSecurityRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import org.apollo.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 密码策略校验器。
 *
 * <p>校验口径（与前端 UserBasicInfoForm / UserResetPassword 保持一致）：
 * <ol>
 * <li>非空；</li>
 * <li>泄露黑名单：sys_password_block 等值命中启用条目即拒绝（与保存用户 saveCheck 同口径）；</li>
 * <li>基线强度：至少 6 位且同时包含字母与数字；</li>
 * <li>租户策略覆盖：sys_password_security 中启用的策略若开启 strengthCheck 且配置了
 * strengthPatternRegexp，则以策略正则替代基线强度——策略表此前仅 CRUD 无消费方，此处
 * 首次接入其强度校验语义；正则非法或策略缺失时回落基线，不阻断业务。</li>
 * </ol>
 * </p>
 *
 * <p>备注：保存用户（saveCheck）目前仅校验泄露黑名单，未接强度校验——接入会影响租户
 * 引导的管理员密码与既有调用方，待单独评估后再统一。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordPolicyValidator {

    /** 基线强度正则：至少 6 位且同时包含字母与数字（与前端校验口径一致） */
    private static final String BASELINE_STRENGTH_REGEXP = "^(?=.*[A-Za-z])(?=.*\\d).{6,}$";
    private static final String BASELINE_STRENGTH_MESSAGE = "密码至少 6 位，且需同时包含字母和数字";
    private static final String POLICY_STRENGTH_MESSAGE = "密码强度不符合要求，请按密码策略设置更复杂的密码";

    private final PasswordBlockRepository passwordBlockRepository;
    private final PasswordSecurityRepository passwordSecurityRepository;

    /**
     * 管理端重置密码校验：泄露黑名单 + 强度（租户策略优先，基线兜底）。
     *
     * <p>校验失败抛 IllegalArgumentException，由全局异常处理转为业务错误提示。</p>
     */
    public void checkResetPassword(String password) {
        checkForUserSave(password);
    }

    /**
     * 管理端新增用户密码校验：与重置同口径（泄露黑名单 + 强度）。
     *
     * <p>saveCheck 原有的黑名单内联查询迁移至此，避免同一请求重复查询；
     * 强度校验覆盖租户引导、BFF 用户创建等全部 save 通道。</p>
     */
    public void checkForUserSave(String password) {
        ArgumentAssert.notEmpty(password, "密码不能为空");
        checkPasswordBlockList(password);
        checkStrength(password);
    }

    private void checkPasswordBlockList(String password) {
        long counted = passwordBlockRepository.count(new LambdaQueryWrapper<PasswordBlock>()
                .eq(PasswordBlock::getBlockList, password)
                .eq(PasswordBlock::getStatus, Boolean.TRUE));
        ArgumentAssert.isFalse(counted > 0, "该密码存在泄露风险，请重新换个复杂密码");
    }

    private void checkStrength(String password) {
        String regexp = BASELINE_STRENGTH_REGEXP;
        String message = BASELINE_STRENGTH_MESSAGE;
        String policyRegexp = tenantStrengthRegexp();
        if (policyRegexp != null) {
            regexp = policyRegexp;
            message = POLICY_STRENGTH_MESSAGE;
        }
        try {
            if (!Pattern.matches(regexp, password)) {
                ArgumentAssert.isTrue(false, message);
            }
        } catch (PatternSyntaxException e) {
            log.warn("租户密码强度正则非法，回落基线强度校验: {}", regexp);
            if (!Pattern.matches(BASELINE_STRENGTH_REGEXP, password)) {
                ArgumentAssert.isTrue(false, BASELINE_STRENGTH_MESSAGE);
            }
        }
    }

    /** 读取当前租户启用的强度策略正则；未配置/未启用返回 null（回落基线）。 */
    private String tenantStrengthRegexp() {
        try {
            PasswordSecurity policy = passwordSecurityRepository.getOne(
                    new LambdaQueryWrapper<PasswordSecurity>()
                            .eq(PasswordSecurity::getStatus, Boolean.TRUE)
                            .eq(PasswordSecurity::getStrengthCheck, Boolean.TRUE)
                            .last("LIMIT 1"),
                    false);
            if (policy == null) {
                return null;
            }
            String regexp = policy.getStrengthPatternRegexp();
            return regexp == null || regexp.trim().isEmpty() ? null : regexp.trim();
        } catch (Exception e) {
            log.warn("读取租户密码强度策略失败，回落基线强度校验", e);
            return null;
        }
    }
}
