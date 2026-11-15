package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientFlowBindingRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientFlowBindingMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 客户端Flow绑定 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Repository
public class ApplicationClientFlowBindingRepositoryImpl extends ServiceImpl<ApplicationClientFlowBindingMapper, ApplicationClientFlowBinding> implements ApplicationClientFlowBindingRepository {

}
