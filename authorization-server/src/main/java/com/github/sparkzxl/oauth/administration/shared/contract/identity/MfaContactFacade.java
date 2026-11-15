package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * MFA联系方式Facade。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
public interface MfaContactFacade {

    /**
     * 揭示手机号编号。
     *
     * @param tenantId  租户ID
     * @param subjectId 主体ID
     * @return 字符串结果
     */
    String revealPhoneNumber(TenantId tenantId, SubjectId subjectId);

    /**
     * 揭示邮箱。
     *
     * @param tenantId  租户ID
     * @param subjectId 主体ID
     * @return 字符串结果
     */
    String revealEmail(TenantId tenantId, SubjectId subjectId);
}
