package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;

/**
 * <p>
 * 企业信息表 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Mapper
public interface EnterpriseMapper extends SuperMapper<Enterprise> {

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @Select("SELECT * FROM sys_enterprise WHERE is_delete = 0;")
    List<Enterprise> list();

}
