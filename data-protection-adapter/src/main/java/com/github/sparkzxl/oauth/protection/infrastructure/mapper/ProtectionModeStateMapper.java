package com.github.sparkzxl.oauth.protection.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectionModeState;

/**
 * 受保护字段运行模式状态 Mapper。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ProtectionModeStateMapper extends SuperMapper<ProtectionModeState> {
}
