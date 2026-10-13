package org.apollo.oauth.administration.access.application.service;

import java.util.List;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.apollo.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * 扩展属性 服务类
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:43:36
 */
public interface ExtendedAttributeService {

    /**
     * 保存扩展属性
     *
     * @param templateCode 模版code
     * @param ownerId      所属对象ID
     * @param t            数据
     */
    void saveExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t);

    /**
     * 查询所属对象ID列表
     *
     * @param templateCode  模版code
     * @param conditionList 属性查询条件集合
     * @return List<Long>
     */
    List<Long> findOwnerIds(String templateCode, List<AttributeCondition> conditionList);

    /**
     * 根据所属对象ID删除属性
     *
     * @param templateCode 模版code
     * @param ownerId      所属对象ID
     */
    void deleteByOwnerId(String templateCode, Long ownerId);

    /**
     * 物理删除属性
     *
     * @param templateCode 模版code
     * @param ownerId      所属对象ID
     */
    void deletePhysicalByOwnerId(String templateCode, Long ownerId);

    /**
     * 根据所属对象ID列表删除属性
     *
     * @param templateCode 模版code
     * @param ownerIds     所属对象ID列表
     */
    void deleteByOwnerIds(String templateCode, List<Long> ownerIds);
}
