package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;

/**
 * <p>
 * 角色属性 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface RoleAttributeRepository extends IService<RoleAttribute> {


    /**
     * 批量保存角色属性
     *
     * @param extendedAttribute 扩展属性
     */
    void saveAttributeBatch(ExtendedAttribute extendedAttribute);

    /**
     * 根据角色ID删除角色属性
     *
     * @param ownerId 角色ID
     */
    void deleteAttributeByOwnerId(Long ownerId);

    /**
     * 根据角色ID物理删除角色属性
     *
     * @param ownerId 角色ID
     */
    void deletePhysicalAttributeByOwnerId(Long ownerId);

    /**
     * 根据角色ID列表删除角色属性
     *
     * @param ownerIds 角色ID列表
     */
    void deleteAttributeByOwnerIds(List<Long> ownerIds);

}
