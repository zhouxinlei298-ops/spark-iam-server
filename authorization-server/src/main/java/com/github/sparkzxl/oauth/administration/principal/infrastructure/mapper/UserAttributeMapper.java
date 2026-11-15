package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;

/**
 * <p>
 * 用户属性 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface UserAttributeMapper extends BaseMapper<UserAttribute> {

    /**
     * 根据用户ID物理删除用户属性
     *
     * @param ownerId 用户ID
     */
    @Delete("DELETE FROM sys_user_attribute WHERE user_id = #{ownerId};")
    void deletePhysicalAttributeByOwnerId(@Param(value = "ownerId") Long ownerId);
}
