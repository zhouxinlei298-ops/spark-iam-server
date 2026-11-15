package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;

/**
 * 用户身份查询对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface UserIdentityQuery {

    /**
     * 查询主体ID。
     *
     * @param subjectId 主体ID
     * @return 处理结果
     */
    AuthenticatedIdentitySnapshot findBySubjectId(SubjectId subjectId);

    /**
     * 查询用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 处理结果
     */
    AuthenticatedIdentitySnapshot findByUsername(String tenantId, String username);
}
