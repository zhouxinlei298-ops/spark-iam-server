package org.apollo.oauth.administration.organization.application.model;

import lombok.Getter;

/**
 * 组织动态属性一次写入协调结果。
 *
 * <p>仅包含计数，不包含属性值或投影敏感字段，可用于测试断言和安全审计。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Getter
public final class OrganizationProtectedAttributeWriteResult {

    private final int protectedUpdated;
    private final int protectedPreserved;
    private final int protectedAbsent;

    /**
     * OrganizationProtectedAttributeWriteResult构造器。
     *
     * @param protectedUpdated   保护Updated参数
     * @param protectedPreserved 保护Preserved参数
     * @param protectedAbsent    保护Absent参数
     */
    public OrganizationProtectedAttributeWriteResult(int protectedUpdated, int protectedPreserved,
                                                     int protectedAbsent) {
        this.protectedUpdated = protectedUpdated;
        this.protectedPreserved = protectedPreserved;
        this.protectedAbsent = protectedAbsent;
    }

}
