package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import com.github.sparkzxl.iam.sso.SubjectIndexKey;

/**
 * <p>
 * 租户主体索引键工厂契约
 * </p>
 * <p>
 * 面向 Administration 应用服务的稳定端口，由 IAM 宿主适配层把 Apollo 租户与主体合成为不透明索引键。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-28 11:05:00
 */
public interface TenantSubjectIndexKeyFactory {

    /**
     * 创建租户主体的不透明索引键
     *
     * @param tenantId 租户 ID
     * @param subject  用户主体 ID
     * @return SSO 主体索引键
     */
    SubjectIndexKey create(String tenantId, String subject);
}
