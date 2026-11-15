package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * <p>
 * 已发布 Flow 定义内容摘要的一次性重算结果。
 * </p>
 *
 * <p>预演（{@code apply=false}）只读取并按当前算法重算，不做任何写入；落库（{@code apply=true}）
 * 才更新摘要。{@code entries} 只列出摘要不一致的定义，完全一致时不返回明细。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Data
public class FlowContentHashRecalculationResult {

    /**
     * 是否已落库；false 表示只读预演。
     */
    private boolean applied;

    /**
     * 重算覆盖的租户；为空表示本次只覆盖平台默认定义。
     */
    private String tenantId;

    /**
     * 扫描到的定义数量（含已退役版本）。
     */
    private int scanned;

    /**
     * 摘要与库中存储值不一致的定义数量。
     */
    private int mismatched;

    /**
     * 实际写入的行数；预演时恒为 0。
     */
    private int updated;

    /**
     * 落库后复算仍不一致的定义数量；预演时等于 {@code mismatched}。
     */
    private int remainingMismatched;

    /**
     * 摘要不一致的明细。
     */
    private List<Entry> entries = new ArrayList<>();

    /**
     * <p>
     * 单条定义的摘要重算明细。
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-09-19
     */
    @Data
    public static class Entry {

        /**
         * 定义来源：{@code PLATFORM_DEFAULT} 或 {@code TENANT_CUSTOM}。
         */
        private String source;

        /**
         * 租户标识；平台默认定义为空。
         */
        private String tenantId;

        /**
         * Flow 键。
         */
        private String flowKey;

        /**
         * 版本号。
         */
        private Integer version;

        /**
         * 定义状态：{@code PUBLISHED} 或 {@code RETIRED}。
         */
        private String status;

        /**
         * 库中存储的摘要。
         */
        private String storedHash;

        /**
         * 按当前算法重算得到的摘要。
         */
        private String calculatedHash;

        /**
         * 该行是否已在本次调用中更新。
         */
        private boolean updated;
    }
}
