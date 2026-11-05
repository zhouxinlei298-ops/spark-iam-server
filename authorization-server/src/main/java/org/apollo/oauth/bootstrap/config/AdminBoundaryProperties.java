package org.apollo.oauth.bootstrap.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Console 管理面 Bearer 边界配置（A-01，2026-11-05）。
 *
 * <p>目标不变量：{@code /admin/**}（含挂入同一拦截器的三个历史裸前缀）是 console
 * 唯一调用边界，管理调用必须同时满足——令牌 {@code authorized_resource} 命中
 * {@link #consoleResource}、携带路由所需 scope（read/write，平台路径另需 platform）、
 * {@code userType=master}、平台路径绑定租户为 master。旧令牌（无 resource）默认 403，
 * 仅可按 client 显式开启限时迁移例外（默认关闭）。</p>
 *
 * <p>{@link #consoleResource} 无默认值：缺失即启动失败（fail-fast，不落 pass-through）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Data
@ConfigurationProperties(prefix = "spark-iam.admin-boundary")
public class AdminBoundaryProperties {

    /**
     * Console 面 resource indicator（如 {@code https://<issuer>/admin}）；必填，缺失启动失败。
     */
    private String consoleResource = "";

    /**
     * 读操作所需 scope。
     */
    private String readScope = "iam.admin.read";

    /**
     * 写操作所需 scope。
     */
    private String writeScope = "iam.admin.write";

    /**
     * 平台路径（/admin/platform/**）额外所需 scope。
     */
    private String platformScope = "iam.admin.platform";

    /**
     * 迁移期例外开关：true 时仅 {@link #legacyAllowedClientIds} 中的 client 可用无 resource 旧令牌。
     */
    private boolean legacyEnabled = false;

    /**
     * 限时迁移例外 client 白名单（默认空）。
     */
    private List<String> legacyAllowedClientIds = new ArrayList<>();
}
