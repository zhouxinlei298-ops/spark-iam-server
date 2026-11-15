package com.github.sparkzxl.oauth.protection.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldRevealAudit;

/**
 * 受保护字段明文揭示审计 Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Mapper
public interface ProtectedFieldRevealAuditMapper extends BaseMapper<ProtectedFieldRevealAudit> {
}
