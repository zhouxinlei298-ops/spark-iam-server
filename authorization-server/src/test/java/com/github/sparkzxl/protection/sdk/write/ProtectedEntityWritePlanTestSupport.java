package com.github.sparkzxl.protection.sdk.write;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.operation.PreparedProtection;

/**
 * 测试专用写入计划工厂；仅用于在同一包内构造不可变的受保护写入计划。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
public final class ProtectedEntityWritePlanTestSupport {

    private ProtectedEntityWritePlanTestSupport() {
    }

    /**
     * 联系方式计划。
     *
     * @param ownerId     所有者ID
     * @param fieldCode   字段编码参数
     * @param fieldName   字段名称参数
     * @param maskedValue masked值参数
     * @return 处理结果
     */
    public static ProtectedEntityWritePlan contactPlan(Long ownerId, String fieldCode, String fieldName,
                                                       String maskedValue) {
        ProtectionDescriptor descriptor = new ProtectionDescriptor("user", fieldName, "USER", fieldCode,
                "self-contact-change", null, "MOBILE", "EXACT");
        PreparedProtection prepared = new PreparedProtection(descriptor, "test-ciphertext", maskedValue,
                "test-exact-index", "test-provider", "1", 1, 1);
        ProtectedFieldWriteResult field = new ProtectedFieldWriteResult(ownerId, "USER", prepared);
        return new ProtectedEntityWritePlan(ownerId, "USER", Arrays.asList(field),
                new LinkedHashSet<String>(), new LinkedHashSet<String>());
    }
}
