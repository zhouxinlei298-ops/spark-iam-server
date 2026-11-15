package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserConsentRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserConsent;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserConsentMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户协议同意记录仓储实现
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Repository
public class UserConsentRepositoryImpl extends ServiceImpl<UserConsentMapper, UserConsent>
        implements UserConsentRepository {
}
