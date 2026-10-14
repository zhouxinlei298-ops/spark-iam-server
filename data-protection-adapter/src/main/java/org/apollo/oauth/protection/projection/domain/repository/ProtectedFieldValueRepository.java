package org.apollo.oauth.protection.projection.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;

/**
 * 保护字段值仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
public interface ProtectedFieldValueRepository extends IService<ProtectedFieldValue> {

    /**
     * 获取。
     *
     * @param tenantId  租户ID
     * @param ownerType 所有者类型参数
     * @param ownerId   所有者ID
     * @param fieldCode 字段编码参数
     * @return 处理结果
     */
    ProtectedFieldValue get(String tenantId, String ownerType, Long ownerId, String fieldCode);

    /**
     * 列表。
     *
     * @param tenantId  租户ID
     * @param ownerType 所有者类型参数
     * @param ownerIds  所有者ID集合
     * @param fieldCode 字段编码参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds, String fieldCode);

    /**
     * 列表。
     *
     * @param tenantId  租户ID
     * @param ownerType 所有者类型参数
     * @param ownerIds  所有者ID集合
     * @return 结果列表，无匹配记录时为空
     */
    List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds);

    /**
     * 查询EqIdx列表。
     *
     * @param tenantId  租户ID
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     * @param eqIdx     eqIdx参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ProtectedFieldValue> listByEqIdx(String tenantId, String ownerType, String fieldCode, String eqIdx);

    /**
     * 统计租户和字段范围内的保护投影数量。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @return 投影数量
     */
    long countByScope(String tenantId, String ownerType, String fieldCode);

    /**
     * 统计租户和字段范围内投影元数据与精确索引完整的投影数量。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @return 完整投影数量
     */
    long countCompleteByScope(String tenantId, String ownerType, String fieldCode);

    /**
     * 替换。
     *
     * @param value 值参数
     * @return 是否成功
     */
    boolean replace(ProtectedFieldValue value);

    /**
     * 删除。
     *
     * @param tenantId   租户ID
     * @param ownerType  所有者类型参数
     * @param ownerId    所有者ID
     * @param fieldCodes 字段编码参数
     */
    void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes);

    /**
     * 删除All。
     *
     * @param tenantId  租户ID
     * @param ownerType 所有者类型参数
     * @param ownerId   所有者ID
     */
    void deleteAll(String tenantId, String ownerType, Long ownerId);

}
