package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;

/**
 * <p>
 * 组织属性 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface OrganizationAttributeRepository extends IService<OrganizationAttribute> {


    /**
     * 批量保存组织属性
     *
     * @param extendedAttribute 扩展属性
     */
    void saveAttributeBatch(ExtendedAttribute extendedAttribute);

    /**
     * 根据组织ID删除组织属性
     *
     * @param ownerId 组织ID
     */
    void deleteAttributeByOwnerId(Long ownerId);

    /**
     * 根据组织ID物理删除组织属性
     *
     * @param ownerId 组织ID
     */
    void deletePhysicalAttributeByOwnerId(Long ownerId);

    /**
     * 根据组织ID列表删除组织属性
     *
     * @param ownerIds 组织ID列表
     */
    void deleteAttributeByOwnerIds(List<Long> ownerIds);
}
