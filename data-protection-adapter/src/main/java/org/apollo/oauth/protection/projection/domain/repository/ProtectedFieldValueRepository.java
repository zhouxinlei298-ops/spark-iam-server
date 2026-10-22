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
     * 按租户、主体和字段编码获取唯一保护投影。
     *
     * @param tenantId  租户ID
     * @param ownerType 主体类型
     * @param ownerId   主体 ID
     * @param fieldCode 保护字段编码
     * @return 唯一匹配的保护投影；无匹配时返回 null
     */
    ProtectedFieldValue get(String tenantId, String ownerType, Long ownerId, String fieldCode);

    /**
     * 查询主体集合在指定保护字段下的投影。
     *
     * @param tenantId  租户ID
     * @param ownerType 主体类型
     * @param ownerIds  主体 ID 集合
     * @param fieldCode 保护字段编码
     * @return 结果列表，无匹配记录时为空
     */
    List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds, String fieldCode);

    /**
     * 查询主体集合下的全部保护投影。
     *
     * @param tenantId  租户ID
     * @param ownerType 主体类型
     * @param ownerIds  主体 ID 集合
     * @return 结果列表，无匹配记录时为空
     */
    List<ProtectedFieldValue> list(String tenantId, String ownerType, Collection<Long> ownerIds);

    /**
     * 按精确等值索引查询指定保护字段的投影。
     *
     * @param tenantId  租户ID
     * @param ownerType 主体类型
     * @param fieldCode 保护字段编码
     * @param eqIdx     等值检索索引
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
     * 按投影自然键插入或以版本号乐观替换投影。
     *
     * @param value 待写入的保护投影
     * @return 新增或更新成功返回 true；并发版本冲突或更新未命中返回 false
     */
    boolean replace(ProtectedFieldValue value);

    /**
     * 删除主体在指定字段编码集合下的保护投影。
     *
     * @param tenantId   租户ID
     * @param ownerType  主体类型
     * @param ownerId    主体 ID
     * @param fieldCodes 待删除的保护字段编码集合；为空时不执行删除
     */
    void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes);

    /**
     * 删除主体在指定范围内的全部保护投影。
     *
     * @param tenantId  租户ID
     * @param ownerType 主体类型
     * @param ownerId   主体 ID
     */
    void deleteAll(String tenantId, String ownerType, Long ownerId);

}
