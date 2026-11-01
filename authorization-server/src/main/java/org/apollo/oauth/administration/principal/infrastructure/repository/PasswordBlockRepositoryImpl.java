package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apache.commons.lang3.StringUtils;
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

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean containsEnabled(String password) {
        if (StringUtils.isEmpty(password)) {
            return false;
        }
        // 名单是管理端维护的公开弱口令小表；租户范围由隐式租户条件限定，与原等值查询同口径。
        return list(new LambdaQueryWrapper<PasswordBlock>()
                .select(PasswordBlock::getBlockList)
                .eq(PasswordBlock::getStatus, Boolean.TRUE))
                .stream()
                .anyMatch(entry -> password.equals(entry.getBlockList()));
    }
}
