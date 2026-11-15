package com.github.sparkzxl.oauth.administration.platform.application.port;

import java.util.List;

/**
 * <p>
 * 受保护实体批量字段访问端口。
 * </p>
 *
 * <p>业务领域拥有实体表和字段映射；platform protection 通过该端口执行存量巡检和单字段读写。
 * 调用方维持原租户上下文；实体、字段或保护映射缺失时必须失败关闭。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.StaticProtectedFieldBulkAdapter
 */
public interface ProtectedFieldBulkPort {

    /**
     * 分页读取用于存量扫描的实体主键。
     *
     * @param cursorRecordId 上一次扫描到的最大主键
     * @param limit          单批最大数量
     * @return 大于游标且按主键升序排列的主键列表
     */
    List<Long> nextIds(long cursorRecordId, int limit);

    /**
     * 统计实体总行数。
     *
     * @return 有效主键对应的实体数量
     */
    long countOwners();

    /**
     * 统计目标字段已按保护信封写入的行数。
     *
     * @param column         物理列名
     * @param envelopePrefix 保护信封前缀
     * @return 已保护行数
     */
    long countProtectedOwners(String column, String envelopePrefix);

    /**
     * 统计目标字段仍是明文的行数。
     *
     * @param column         物理列名
     * @param envelopePrefix 保护信封前缀
     * @return 未保护行数
     */
    long countPlainOwners(String column, String envelopePrefix);

    /**
     * 读取实体中指定受保护字段的明文。
     *
     * @param ownerId   实体主键
     * @param fieldCode 保护字段编码
     * @return 字段明文；实体或字段值不存在时返回 {@code null}
     */
    String readField(Long ownerId, String fieldCode);

    /**
     * 写入实体中指定受保护字段的明文。
     *
     * @param ownerId   实体主键
     * @param fieldCode 保护字段编码
     * @param value     新明文值
     * @return 实体行已更新时返回 {@code true}；未更新到行时返回 {@code false}
     * @throws com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException 字段映射缺失或保护写入失败时抛出
     */
    boolean writeField(Long ownerId, String fieldCode, String value);

    /**
     * 将业务字段名解析为实体物理列名。
     *
     * @param fieldName 业务字段名
     * @return 物理列名
     * @throws com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException 字段未映射时抛出
     */
    String physicalColumn(String fieldName);
}
