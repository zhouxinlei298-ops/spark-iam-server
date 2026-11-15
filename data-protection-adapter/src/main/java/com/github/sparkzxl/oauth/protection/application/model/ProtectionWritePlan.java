package com.github.sparkzxl.oauth.protection.application.model;

import java.util.Map;

/**
 * 业务写入回调可见的保护字段写入计划。
 *
 * <p>PROTECTED 模式由 SDK 计划适配；DIRECT 模式按实体实际提交值生成，
 * 不读取也不推断数据库中的旧掩码。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionWritePlan {

    /**
     * 当前字段是否写入提交值。
     *
     * @param fieldCode 保护字段编码
     * @return true 表示写入
     */
    boolean shouldWrite(String fieldCode);

    /**
     * 当前字段是否清空。
     *
     * @param fieldCode 保护字段编码
     * @return true 表示清空
     */
    boolean shouldClear(String fieldCode);

    /**
     * 当前字段是否保留旧值。
     *
     * @param fieldCode 保护字段编码
     * @return true 表示保留
     */
    boolean shouldPreserve(String fieldCode);

    /**
     * 返回写入成功后的掩码值。
     *
     * @return 字段编码到掩码值的映射
     */
    Map<String, String> maskedValues();
}
