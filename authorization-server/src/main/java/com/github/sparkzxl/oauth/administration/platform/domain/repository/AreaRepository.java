package com.github.sparkzxl.oauth.administration.platform.domain.repository;


import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;

/**
 * <p>
 * 地区表 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface AreaRepository extends SuperCacheService<Area>, LoadService {

    /**
     * 根据行政区划编码查询地区信息
     *
     * @param code 行政区划编码
     * @return Area
     */
    Area getAreaByCode(String code);
}
