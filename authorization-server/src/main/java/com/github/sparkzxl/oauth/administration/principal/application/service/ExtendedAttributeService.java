package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.List;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * 扩展属性 服务类
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:43:36
 */
public interface ExtendedAttributeService {

    /**
     * 保存扩展属性（全量初始化，适用于新增）
     *
     * <p>模板内全部字段都会写入，未传取值时应用字段默认值。</p>
     *
     * @param templateCode 模版code
     * @param ownerId      所属对象ID
     * @param t            数据
     */
    void saveExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t);

    /**
     * 更新扩展属性（部分更新，适用于修改）
     *
     * <p>更新契约：customData 未传（null 或空对象）时不做任何变动；字段取值未传（键不存在或取值为
     * null）时该字段保持原值，不应用默认值；仅传入取值的字段按模板转换并校验后更新。</p>
     *
     * @param templateCode 模版code
     * @param ownerId      所属对象ID
     * @param t            数据
     */
    void updateExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t);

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
