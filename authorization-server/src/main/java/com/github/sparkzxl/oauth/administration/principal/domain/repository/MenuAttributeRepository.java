package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;

/**
 * <p>
 * 菜单属性 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface MenuAttributeRepository extends IService<MenuAttribute> {


    /**
     * 保存菜单属性
     *
     * @param extendedAttribute 扩展属性
     */
    void saveAttributeBatch(ExtendedAttribute extendedAttribute);

    /**
     * 删除菜单属性
     *
     * @param ownerId 菜单ID
     */
    void deleteAttributeByOwnerId(Long ownerId);

    /**
     * 物理删除菜单属性
     *
     * @param ownerId 菜单ID
     */
    void deletePhysicalAttributeByOwnerId(Long ownerId);

    /**
     * 批量删除菜单属性
     *
     * @param ownerIds 菜单ID列表
     */
    void deleteAttributeByOwnerIds(List<Long> ownerIds);

}
