package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局表登记表（A-11，2026-11-05）。
 *
 * <p>ignore-table（{@code config/bootstrap-mybatis.yaml}）中的平台级全局表不受
 * MyBatis-Plus 隐式租户过滤，任何租户用户经 {@code /admin/**} 均可读写。本登记表
 * 把这些全局表与其 HTTP 管理基路径绑定（与 {@code GlobalTableWriteGuardInterceptor}
 * 和架构测试同源消费），HTTP 写操作要求平台管理员（master 租户 +
 * {@code userType=master}）。</p>
 *
 * <p><b>登记 ≠ 表级防护闭环</b>：全局表是跨服务共享面，Dubbo SDK 消费方、共享库
 * 直连的其他服务进程、本进程非 HTTP 入口都不经这些基路径——那些写入路径的防护
 * 分别归属 A-12/U8（Dubbo allowlist）、部署契约与 A-06/U8 的 Repository 级架构
 * 门禁。本表只承诺「HTTP 管理面写这些表必须过守卫」。</p>
 *
 * <p><b>新增全局表必须同步三处</b>：ignore-table、本登记表、架构测试
 * {@code GlobalTableRegistryArchitectureTest} 的必含清单。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public final class GlobalTableRegistry {

    /**
     * 全局表 → 管理 API 基路径（保持插入顺序供测试产出稳定清单）。
     */
    private static final Map<String, String> TABLE_TO_BASE_PATH;

    /**
     * 需要平台管理员写守卫的 {@code /admin/**} 基路径清单（供拦截器注册）。
     */
    private static final String[] PROTECTED_BASE_PATHS;

    static {
        Map<String, String> registry = new LinkedHashMap<>();
        registry.put("sys_oauth_scope", "/admin/platform/oauth-scope");
        registry.put("sys_scope_claim_mapper", "/admin/platform/scope-claim-mapper");
        registry.put("sys_oss_storage_config", "/admin/platform/oss-storage-config");
        registry.put("sys_oss_purpose_binding", "/admin/platform/oss-purpose-binding");
        registry.put("sys_oss_publication_target", "/admin/platform/oss-publication-target");
        registry.put("sys_work_order_template", "/admin/work-order-template");
        registry.put("sys_work_order_template_field", "/admin/work-order-template");
        registry.put("sys_platform_flow_definition", "/admin/platform/auth-flows");
        registry.put("sys_platform_flow_edge", "/admin/platform/auth-flows");
        registry.put("sys_platform_flow_group", "/admin/platform/auth-flows");
        registry.put("sys_iam_sign_key", "/admin/platform/signing-keys");
        TABLE_TO_BASE_PATH = Collections.unmodifiableMap(registry);
        PROTECTED_BASE_PATHS = registry.values().stream().distinct().toArray(String[]::new);
    }

    private GlobalTableRegistry() {
    }

    /**
     * 获取全局表到基路径的只读登记。
     *
     * @return 只读映射
     */
    public static Map<String, String> tableToBasePath() {
        return TABLE_TO_BASE_PATH;
    }

    /**
     * 获取受保护基路径清单。
     *
     * @return 基路径数组副本
     */
    public static String[] protectedBasePaths() {
        return Arrays.copyOf(PROTECTED_BASE_PATHS, PROTECTED_BASE_PATHS.length);
    }
}
