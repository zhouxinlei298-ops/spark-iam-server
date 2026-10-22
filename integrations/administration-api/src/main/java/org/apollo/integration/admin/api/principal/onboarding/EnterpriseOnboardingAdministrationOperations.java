package org.apollo.integration.admin.api.principal.onboarding;

import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;

/**
 * 企业初始化与用户关联能力；不属于普通企业 CRUD。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface EnterpriseOnboardingAdministrationOperations {

    /**
     * 在原服务事务中初始化企业并关联已有用户。
     *
     * @param command 企业初始化参数与待关联用户标识
     * @return 已初始化企业的稳定引用；服务端校验或事务失败时抛出业务异常
     */
    EnterpriseRef onboardEnterprise(OnboardEnterpriseCommand command);
}
