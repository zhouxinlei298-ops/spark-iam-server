package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import org.apollo.oauth.administration.principal.infrastructure.mapper.PasswordBlockMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 密码拦截 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Repository
public class PasswordBlockRepositoryImpl extends ServiceImpl<PasswordBlockMapper, PasswordBlock> implements PasswordBlockRepository {

}
