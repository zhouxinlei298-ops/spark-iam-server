package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.principal.domain.repository.UserGroupRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.UserGroup;
import org.apollo.oauth.administration.principal.infrastructure.mapper.UserGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户组 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Repository
public class UserGroupRepositoryImpl extends ServiceImpl<UserGroupMapper, UserGroup> implements UserGroupRepository {
}
