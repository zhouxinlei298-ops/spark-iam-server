package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserConsent;

/**
 * <p>
 * 用户协议同意记录 Mapper
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Mapper
public interface UserConsentMapper extends SuperMapper<UserConsent> {
}
