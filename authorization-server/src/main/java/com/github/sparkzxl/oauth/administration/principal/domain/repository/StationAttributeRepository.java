package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;

/**
 * <p>
 * 岗位属性 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-30
 */
public interface StationAttributeRepository extends IService<StationAttribute> {


    /**
     * 批量保存岗位属性
     *
     * @param extendedAttribute 扩展属性
     */
    void saveAttributeBatch(ExtendedAttribute extendedAttribute);

    /**
     * 根据岗位ID删除岗位属性
     *
     * @param ownerId 岗位ID
     */
    void deleteAttributeByOwnerId(Long ownerId);

    /**
     * 根据岗位ID物理删除岗位属性
     *
     * @param ownerId 岗位ID
     */
    void deletePhysicalAttributeByOwnerId(Long ownerId);

    /**
     * 根据岗位ID列表删除岗位属性
     *
     * @param ownerIds 岗位ID列表
     */
    void deleteAttributeByOwnerIds(List<Long> ownerIds);

}
