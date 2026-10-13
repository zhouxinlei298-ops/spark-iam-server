package org.apollo.oauth.administration.organization.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.Position;

/**
 * <p>
 * 职位信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
@Mapper
public interface PositionMapper extends BaseMapper<Position> {

}
