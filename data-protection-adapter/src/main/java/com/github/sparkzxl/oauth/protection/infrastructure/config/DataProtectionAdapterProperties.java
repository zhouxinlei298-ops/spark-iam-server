package com.github.sparkzxl.oauth.protection.infrastructure.config;

import java.util.Arrays;
import java.util.Collections;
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
@ConfigurationProperties(prefix = "spark.iam.data-protection.adapter")
public class DataProtectionAdapterProperties {

    /** 主应用同根包下 adapter Mapper 的显式扫描根。 */
    private String mapperBasePackage = "com.github.sparkzxl.oauth.protection.infrastructure.mapper";

    /** Mapper XML 资源位置；authorization-server 的 MyBatis 配置保持等价值。 */
    private List<String> mapperLocations = Arrays.asList(
            "classpath*:mapper/*.xml",
            "classpath*:mapper/protection/**/*.xml");

    /** 空状态表初始化配置。 */
    private Bootstrap bootstrap = new Bootstrap();

    /**
     * 保护字段 JSON 目录资源位置。
     *
     * <p>组织动态属性保护已整体移除，目录只保留静态实体字段；后续如重新引入动态属性，再显式追加资源。</p>
     */
    private List<String> catalogLocations = Collections.singletonList("protection/protected-fields.json");

    /** 批量治理任务执行预算。 */
    private BulkTask bulkTask = new BulkTask();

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

    public BulkTask getBulkTask() {
        return bulkTask;
    }

    public void setBulkTask(BulkTask bulkTask) {
        this.bulkTask = bulkTask == null ? new BulkTask() : bulkTask;
    }

    /**
     * 批量治理任务执行预算配置。
     *
     * <p>批次大小、单轮批次上限和租约时长只用于控制单次调度的工作量，不改变任务状态机语义。</p>
      * @author zhouxinlei
      * @since 2026-10-23
     */
    public static class BulkTask {

        /** 单个字段单批处理的主体数量。 */
        private int batchSize = 200;

        /** 单轮调度最多执行的批次数，避免长占用调度线程。 */
        private int maxBatchesPerRun = 20;

        /** 任务租约有效时长（毫秒），必须大于单批最大执行预算。 */
        private long leaseMillis = 120_000L;

        /** 单轮调度最多认领的可恢复任务数量。 */
        private int recoverableLimit = 3;

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }

        public int getMaxBatchesPerRun() {
            return maxBatchesPerRun;
        }

        public void setMaxBatchesPerRun(int maxBatchesPerRun) {
            this.maxBatchesPerRun = maxBatchesPerRun;
        }

        public long getLeaseMillis() {
            return leaseMillis;
        }

        public void setLeaseMillis(long leaseMillis) {
            this.leaseMillis = leaseMillis;
        }

        public int getRecoverableLimit() {
            return recoverableLimit;
        }

        public void setRecoverableLimit(int recoverableLimit) {
            this.recoverableLimit = recoverableLimit;
        }
    }

    /**
     * 运行模式空表初始化配置。
      * @author zhouxinlei
      * @since 2026-10-23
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
