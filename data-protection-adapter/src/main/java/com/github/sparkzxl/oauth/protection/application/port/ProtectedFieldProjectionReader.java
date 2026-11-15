package com.github.sparkzxl.oauth.protection.application.port;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 业务读取路径使用的保护投影只读端口。
 *
 * <p>端口只返回主体、字段和掩码结果，不向业务层暴露投影实体、密文索引构建器或 SDK 类型。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectedFieldProjectionReader {

    /**
     * 按明文精确值查询投影主体 ID。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @param plaintext 明文精确值
     * @return 主体 ID 列表
     */
    List<Long> findOwnerIdsByExactValue(String tenantId, String ownerType, String fieldCode, String plaintext);

    /**
     * 查询一批主体在单个字段的掩码。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param ownerIds  主体 ID
     * @param fieldCode 字段编码
     * @return 主体 ID 到掩码的映射
     */
    Map<Long, String> maskedValues(String tenantId, String ownerType, Collection<Long> ownerIds, String fieldCode);

    /**
     * 查询单个主体在一组字段的掩码。
     *
     * @param tenantId   租户 ID
     * @param ownerType  主体类型
     * @param ownerId    主体 ID
     * @param fieldCodes 字段编码
     * @return 字段编码到掩码的映射
     */
    Map<String, String> maskedValuesByField(String tenantId, String ownerType, Long ownerId,
                                            Collection<String> fieldCodes);

    /**
     * 查询单个主体单个字段的掩码。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param ownerId   主体 ID
     * @param fieldCode 字段编码
     * @return 掩码，无投影时为 null
     */
    String maskedValue(String tenantId, String ownerType, Long ownerId, String fieldCode);
}
