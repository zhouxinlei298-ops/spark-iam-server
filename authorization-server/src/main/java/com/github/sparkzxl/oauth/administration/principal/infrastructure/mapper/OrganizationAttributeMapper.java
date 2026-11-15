package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationAttribute;

/**
 * <p>
 * 组织属性 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface OrganizationAttributeMapper extends BaseMapper<OrganizationAttribute> {

    /**
     * 根据菜单ID物理删除菜单属性
     *
     * @param ownerId 组织ID
     */
    @Delete("DELETE FROM sys_organization_attribute WHERE organization_id = #{ownerId};")
    void deletePhysicalAttributeByOwnerId(@Param(value = "ownerId") Long ownerId);
}
