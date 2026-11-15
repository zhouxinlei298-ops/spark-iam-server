package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;

/**
 * <p>
 * 菜单属性 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface MenuAttributeMapper extends BaseMapper<MenuAttribute> {

    /**
     * 根据菜单ID物理删除菜单属性
     *
     * @param ownerId 菜单ID
     */
    @Delete("DELETE FROM sys_menu_attribute WHERE menu_id = #{ownerId};")
    void deletePhysicalAttributeByOwnerId(@Param(value = "ownerId") Long ownerId);
}
