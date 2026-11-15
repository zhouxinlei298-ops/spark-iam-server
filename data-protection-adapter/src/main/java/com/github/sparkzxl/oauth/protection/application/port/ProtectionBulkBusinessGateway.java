package com.github.sparkzxl.oauth.protection.application.port;

import java.util.List;

/**
 * 批量治理任务访问业务数据的宿主端口。
 *
 * <p>adapter 负责保护转换、投影写入和任务进度推进，但不引用业务实体与业务仓储；业务行的分页扫描、
 * 单字段读取和单字段写回由 authorization-server 实现。实现必须只读写调用方给出字段的物理存储，
 * 不得读取或返回其他业务列，也不得缓存明文、密文或掩码。</p>
 *
 * <p>调用方（任务执行器）已通过 {@code RequestContextScope} 绑定任务所属租户，实现按当前绑定租户访问业务表；
 * 缺少租户上下文时必须 fail-closed，不得退化为跨租户扫描。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectionBulkBusinessGateway {

    /**
     * 判断宿主是否支持该主体类型的批量转换。
     *
     * @param ownerType 主体类型编码
     * @return 支持时返回 true
     */
    boolean supports(String ownerType);

    /**
     * 按主体 ID 游标分页读取待处理主体 ID。
     *
     * @param ownerType      主体类型编码
     * @param cursorRecordId 已处理的最大主体 ID
     * @param limit          单批最大数量
     * @return 按主体 ID 升序排列的 ID 列表，没有更多数据时为空
     */
    List<Long> nextOwnerIds(String ownerType, long cursorRecordId, int limit);

    /**
     * SQL 聚合当前租户下主体总数。
     *
     * @param ownerType 主体类型编码
     * @return 主体总数
     */
    long countOwners(String ownerType);

    /**
     * SQL 聚合业务列为保护信封的非空主体数。
     *
     * @param ownerType      主体类型编码
     * @param fieldCode      保护字段编码
     * @param envelopePrefix 保护信封前缀
     * @return 受保护主体数
     */
    long countProtectedFieldOwners(String ownerType, String fieldCode, String envelopePrefix);

    /**
     * SQL 聚合业务列为非空明文的主体数。
     *
     * @param ownerType      主体类型编码
     * @param fieldCode      保护字段编码
     * @param envelopePrefix 保护信封前缀
     * @return 明文主体数
     */
    long countPlainFieldOwners(String ownerType, String fieldCode, String envelopePrefix);

    /**
     * 读取主体指定保护字段的业务存储值。
     *
     * @param ownerType 主体类型编码
     * @param ownerId   主体 ID
     * @param fieldCode 保护字段编码
     * @return 当前业务存储值；字段为空或无记录时返回 null
     */
    String readFieldValue(String ownerType, Long ownerId, String fieldCode);

    /**
     * 写回主体指定保护字段的业务存储值。
     *
     * <p>调用方保证写回值与来源字段一致，实现不得改写同一行的其他业务列或触发额外保护写入。</p>
     *
     * @param ownerType 主体类型编码
     * @param ownerId   主体 ID
     * @param fieldCode 保护字段编码
     * @param value     新的业务存储值
     */
    void writeFieldValue(String ownerType, Long ownerId, String fieldCode, String value);
}
