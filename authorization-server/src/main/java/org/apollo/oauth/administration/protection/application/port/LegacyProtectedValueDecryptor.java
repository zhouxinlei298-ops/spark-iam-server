package org.apollo.oauth.administration.protection.application.port;

/**
 * <p>
 * 历史受保护字段值解密器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
public interface LegacyProtectedValueDecryptor {

    /**
     * 获取字段所属对象类型
     *
     * @return 对象类型编码
     */
    String ownerType();

    /**
     * 获取字段编码
     *
     * @return 字段编码
     */
    String fieldCode();

    /**
     * 获取历史值来源编码。
     *
     * @return 历史值来源编码
     */
    default String source() {
        return "UNKNOWN";
    }

    /**
     * 解密历史字段值
     *
     * @param legacyCiphertext 历史字段值
     * @return 明文值
     * @throws IllegalStateException 解密失败时抛出
     */
    String decrypt(String legacyCiphertext);
}
