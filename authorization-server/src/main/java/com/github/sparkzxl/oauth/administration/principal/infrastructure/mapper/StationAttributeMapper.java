package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationAttribute;

/**
 * <p>
 * 岗位属性 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-30
 */
@Mapper
public interface StationAttributeMapper extends BaseMapper<StationAttribute> {

    /**
     * 根据岗位ID物理删除岗位属性
     *
     * @param ownerId 岗位ID
     */
    @Delete("DELETE FROM sys_station_attribute WHERE station_id = #{ownerId};")
    void deletePhysicalAttributeByOwnerId(@Param(value = "ownerId") Long ownerId);
}
