package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.principal.domain.repository.PasswordSecurityRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import org.apollo.oauth.administration.principal.infrastructure.mapper.PasswordSecurityMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 密码安全配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Repository
public class PasswordSecurityRepositoryImpl extends ServiceImpl<PasswordSecurityMapper, PasswordSecurity> implements PasswordSecurityRepository {

}
