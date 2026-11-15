package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseCaRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.EnterpriseCa;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.EnterpriseCaMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业CA信息表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Repository
public class EnterpriseCaRepositoryImpl extends ServiceImpl<EnterpriseCaMapper, EnterpriseCa> implements EnterpriseCaRepository {

}
