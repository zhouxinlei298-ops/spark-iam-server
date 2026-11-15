package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;

/**
 * <p>
 * 角色属性 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface RoleAttributeMapper extends BaseMapper<RoleAttribute> {

    /**
     * 根据角色ID物理删除角色属性
     *
     * @param ownerId 角色ID
     */
    @Delete("DELETE FROM sys_role_attribute WHERE role_id = #{ownerId};")
    void deletePhysicalAttributeByOwnerId(@Param(value = "ownerId") Long ownerId);
}
