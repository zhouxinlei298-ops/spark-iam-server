package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantFlowSelectionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户Flow选择状态 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Repository
public class TenantFlowSelectionRepositoryImpl extends ServiceImpl<TenantFlowSelectionMapper, TenantFlowSelection> implements TenantFlowSelectionRepository {

}
