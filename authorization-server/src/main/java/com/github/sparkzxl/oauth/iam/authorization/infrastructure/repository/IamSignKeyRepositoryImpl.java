package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.IamSignKeyMapper;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * IAM签名密钥 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-15 17:11:38
 */
@Repository
public class IamSignKeyRepositoryImpl extends ServiceImpl<IamSignKeyMapper, IamSignKey> implements IamSignKeyRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IamSignKey> listByIssuer(String issuer) {
        return list(new LambdaQueryWrapper<IamSignKey>()
                .eq(IamSignKey::getIssuer, issuer)
                .orderByAsc(IamSignKey::getCreatedAt));
    }

    /** {@inheritDoc} */
    @Override
    public List<IamSignKey> listForManagementByIssuer(String issuer) {
        return list(new LambdaQueryWrapper<IamSignKey>()
                .eq(IamSignKey::getIssuer, issuer)
                .orderByAsc(IamSignKey::getCreatedAt).last(QueryLimiter.listLimitSql()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> selectChangeToken(String issuer) {
        QueryWrapper<IamSignKey> wrapper = new QueryWrapper<IamSignKey>()
                .select("COUNT(*) AS cnt", "MAX(updated_at) AS latest")
                .eq("issuer", issuer);
        List<Map<String, Object>> maps = baseMapper.selectMaps(wrapper);
        return maps == null || maps.isEmpty() ? Collections.emptyMap() : maps.get(0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IamSignKey findActive(String issuer, String algorithm) {
        return getOne(new LambdaQueryWrapper<IamSignKey>()
                .eq(IamSignKey::getIssuer, issuer)
                .eq(IamSignKey::getAlgorithm, algorithm)
                .eq(IamSignKey::getState, IamSignKeyState.ACTIVE.name())
                .eq(IamSignKey::getActiveKeyMarker, "ACTIVE"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int retireCurrentActive(String issuer, String algorithm, Long excludedId, LocalDateTime changedAt) {
        return baseMapper.retireCurrentActive(issuer, algorithm, excludedId, changedAt);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int transition(Long id, IamSignKeyState expectedState, Integer expectedVersion,
                          IamSignKeyState nextState, LocalDateTime changedAt) {
        return baseMapper.transition(id, expectedState.name(), expectedVersion, nextState.name(),
                nextState == IamSignKeyState.ACTIVE ? "ACTIVE" : null,
                nextState == IamSignKeyState.ACTIVE ? changedAt : null,
                nextState == IamSignKeyState.RETIRED ? changedAt : null,
                nextState == IamSignKeyState.REVOKED ? changedAt : null, changedAt);
    }

}