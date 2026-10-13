package org.apollo.oauth.administration.organization.domain.model;

/**
 * 组织动态属性业务行与投影不一致时的 fail-closed 异常。
 *
 * <p>异常消息只包含一致性事实，不包含明文、密文、掩码或精确索引，避免敏感值进入日志和审计。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public class OrganizationProtectedAttributeConsistencyException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * OrganizationProtectedAttributeConsistencyException构造器。
     *
     * @param message 消息参数
     */
    public OrganizationProtectedAttributeConsistencyException(String message) {
        super(message);
    }
}
