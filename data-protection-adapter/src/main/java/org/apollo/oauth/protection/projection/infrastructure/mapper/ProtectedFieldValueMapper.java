package org.apollo.oauth.protection.projection.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;

/**
 * 保护字段值Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ProtectedFieldValueMapper extends SuperMapper<ProtectedFieldValue> {
}
