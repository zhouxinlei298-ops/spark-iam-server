package org.apollo.oauth.administration.application.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientFlowBindingRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientFlowBinding;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationClientFlowBindingMapper;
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
