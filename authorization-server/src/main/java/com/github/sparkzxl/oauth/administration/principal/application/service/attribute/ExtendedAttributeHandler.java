package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import java.util.List;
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
