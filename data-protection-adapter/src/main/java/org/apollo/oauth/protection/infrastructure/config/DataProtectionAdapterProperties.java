package org.apollo.oauth.protection.infrastructure.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据保护适配模块集中配置模型。
 *
 * <p>后续开关、目录路径和治理任务预算只能扩展到本模型；不得在组件中散落读取 Environment
 * 或使用调度注解属性占位符。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@ConfigurationProperties(prefix = "apollo.data-protection.adapter")
public class DataProtectionAdapterProperties {

    /** 主应用同根包下 adapter Mapper 的显式扫描根。 */
    private String mapperBasePackage = "org.apollo.oauth.protection.**.infrastructure.mapper";

    /** Mapper XML 资源位置；authorization-server 的 MyBatis 配置保持等价值。 */
    private List<String> mapperLocations = Arrays.asList(
            "classpath*:mapper/*.xml",
            "classpath*:mapper/protection/**/*.xml");

    /** 空状态表初始化配置。 */
    private Bootstrap bootstrap = new Bootstrap();

    /** 保护字段 JSON 目录资源位置。 */
    private List<String> catalogLocations = Arrays.asList(
            "protection/protected-fields.json",
            "protection/dynamic-protected-attributes.json");

    public String getMapperBasePackage() {
        return mapperBasePackage;
    }

    public void setMapperBasePackage(String mapperBasePackage) {
        this.mapperBasePackage = mapperBasePackage;
    }

    public List<String> getMapperLocations() {
        return mapperLocations;
    }

    public void setMapperLocations(List<String> mapperLocations) {
        this.mapperLocations = mapperLocations;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public void setBootstrap(Bootstrap bootstrap) {
        this.bootstrap = bootstrap == null ? new Bootstrap() : bootstrap;
    }

    public List<String> getCatalogLocations() {
        return catalogLocations;
    }

    public void setCatalogLocations(List<String> catalogLocations) {
        this.catalogLocations = catalogLocations;
    }

    /**
     * 运行模式空表初始化配置。
     */
    public static class Bootstrap {

        /** 空状态表首次写入的运行模式。 */
        private String initialMode = "PROTECTED";

        /** 空状态表首次写入的治理范围。 */
        private String initialScope = "GLOBAL";

        /** 是否允许首次初始化为 DIRECT。 */
        private boolean allowInitialDirect;

        public String getInitialMode() {
            return initialMode;
        }

        public void setInitialMode(String initialMode) {
            this.initialMode = initialMode;
        }

        public String getInitialScope() {
            return initialScope;
        }

        public void setInitialScope(String initialScope) {
            this.initialScope = initialScope;
        }

        public boolean isAllowInitialDirect() {
            return allowInitialDirect;
        }

        public void setAllowInitialDirect(boolean allowInitialDirect) {
            this.allowInitialDirect = allowInitialDirect;
        }
    }
}
