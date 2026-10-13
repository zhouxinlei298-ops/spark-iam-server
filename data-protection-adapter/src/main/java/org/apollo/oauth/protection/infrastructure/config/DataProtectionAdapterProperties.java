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
    private String mapperBasePackage = "org.apollo.oauth.protection.**.mapper";

    /** Mapper XML 资源位置；authorization-server 的 MyBatis 配置保持等价值。 */
    private List<String> mapperLocations = Arrays.asList(
            "classpath*:mapper/*.xml",
            "classpath*:mapper/protection/**/*.xml");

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
}
