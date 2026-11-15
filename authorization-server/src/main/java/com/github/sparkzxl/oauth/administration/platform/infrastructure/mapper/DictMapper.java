package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;

/**
 * <p>
 * 字典项 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Mapper
public interface DictMapper extends SuperMapper<Dict> {

    /**
     * 查询指定类型的启用字典记录数。
     *
     * @param dataType 受控字典类型
     * @param code     受控字典编码
     * @param enabled  预期启用状态
     * @return 启用记录数量
     */
    Long countEnabledDictionary(@Param("dataType") String dataType,
                                @Param("code") String code,
                                @Param("enabled") Boolean enabled);
}
