package org.apollo.oauth.administration.protection.domain.model;

/**
 * 同包测试工厂，用于构造不可变的组织联系电话映射。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class TestDynamicProtectedAttributeMappings {

    private TestDynamicProtectedAttributeMappings() {
    }

    /**
     * 联系方式手机号。
     *
     * @return 处理结果
     */
    public static DynamicProtectedAttributeMapping contactPhone() {
        return new DynamicProtectedAttributeMapping("organization", "ORGANIZATION", "contactPhone",
                "organization", "contactPhone", "ORGANIZATION_CONTACT_PHONE", "ORGANIZATION_PROFILE_WRITE",
                "PHONE", "PHONE", "EXACT");
    }
}
