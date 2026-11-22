package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;

/**
 * 扩展属性操作策略接口
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public interface ExtendedAttributeHandler {

    /**
     * 返回此策略对应的模板类型 code（小写，如 "menu"、"user"）
     *
     * @return 字符串结果
     */
    String templateCode();

    /**
     * 保存属性。
     *
     * @param extendedAttribute extended属性参数
     */
    void saveAttribute(ExtendedAttribute extendedAttribute);

    /**
     * 查询所有者ID。
     *
     * @param conditionList 条件列表
     * @return 结果列表，无匹配记录时为空
     */
    List<Long> findOwnerIds(List<AttributeCondition> conditionList);

    /**
     * 批量读取主体的扩展属性取值，用于列表/树回显聚合；单次查询，不做逐主体往返。
     *
     * @param ownerIds 主体ID集合参数
     * @return 主体ID → (字段编码 → 取值) 的映射，无属性的主体不在结果中
     */
    Map<Long, Map<String, Object>> loadAttributeValues(List<Long> ownerIds);

    /**
     * 判断指定字段取值在当前租户内是否已被其他主体占用（用于唯一字段强制）。
     *
     * @param excludeOwnerId 排除的主体ID参数，更新场景传当前主体
     * @param fieldCode      字段编码参数
     * @param value          待保存取值参数
     * @return true 表示已存在占用取值的其他主体
     */
    boolean existsDuplicateValue(Long excludeOwnerId, String fieldCode, String value);

    /**
     * 删除所有者ID。
     *
     * @param ownerId 所有者ID
     */
    void deleteByOwnerId(Long ownerId);

    /**
     * 删除物理所有者ID。
     *
     * @param ownerId 所有者ID
     */
    void deletePhysicalByOwnerId(Long ownerId);

    /**
     * 删除所有者ID。
     *
     * @param ownerIds 所有者ID集合
     */
    void deleteByOwnerIds(List<Long> ownerIds);
}
