package org.apollo.oauth.administration.identity.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.identity.domain.repository.UserConsentRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserConsent;
import org.apollo.oauth.administration.identity.infrastructure.mapper.UserConsentMapper;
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
