package com.github.sparkzxl.oauth.protection.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue;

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
