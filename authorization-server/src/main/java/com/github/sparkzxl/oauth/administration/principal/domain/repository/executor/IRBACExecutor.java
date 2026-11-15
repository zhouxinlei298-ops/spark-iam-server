package com.github.sparkzxl.oauth.administration.principal.domain.repository.executor;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;

/**
 * RBAC模型数据执行器
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:36:20
 */
public interface IRBACExecutor {

    /**
     * 获取RBAC模型数据
     *
     * @param user 用户信息
     * @return RBACData
     */
    RBACData getRbacData(UserVO user);

    /**
     * 获取RBAC模型数据
     *
     * @param user 用户信息
     * @return RBACData
     */
    RBACData getRbacData(User user);

    /**
     * 保存RBAC模型数据
     *
     * @param user    用户数据
     * @param rbacDto 权限模型保存信息
     */
    void saveRbacData(User user, RBACDTO rbacDto);

    /**
     * RBAC模型
     *
     * @return String
     */
    RBACModelEnum type();
}
