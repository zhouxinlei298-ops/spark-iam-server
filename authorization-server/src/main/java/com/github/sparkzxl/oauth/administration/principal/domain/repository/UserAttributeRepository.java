package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;

/**
 * <p>
 * 用户属性 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface UserAttributeRepository extends IService<UserAttribute> {

    /**
     * 批量保存用户属性
     *
     * @param extendedAttribute 扩展属性
     */
    void saveAttributeBatch(ExtendedAttribute extendedAttribute);

    /**
     * 根据用户ID删除用户属性
     *
     * @param ownerId 用户ID
     */
    void deleteAttributeByOwnerId(Long ownerId);

    /**
     * 根据用户ID物理删除用户属性
     *
     * @param ownerId 用户ID
     */
    void deletePhysicalAttributeByOwnerId(Long ownerId);

    /**
     * 根据用户ID列表删除用户属性
     *
     * @param ownerIds 用户ID列表
     */
    void deleteAttributeByOwnerIds(List<Long> ownerIds);

}
