package org.apollo.oauth.administration.principal.domain.repository.executor;

import org.apollo.oauth.administration.principal.application.model.RBACDTO;
import org.apollo.oauth.administration.principal.infrastructure.entity.RBACData;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.springframework.stereotype.Component;

/**
 * 角色分层模型(用户-组织-角色-权限模型)执行器
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:41:21
 */
@Component
public class RBAC1Executor extends AbstractRBACExecutor {

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACData queryRbacData(Long id, String userType, Long organizationId) {
        RBACData rbacData = new RBACData();
        rbacData.setRbacModel(type().getCode());
        rbacData.setRbacModelName(type().getName());
        return rbacData;
    }

    @Override
    void handleSaveRbacData(User user, RBACDTO rbacDto) {
        // 暂不实现
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACModelEnum type() {
        return RBACModelEnum.RBAC1;
    }

}
