package com.github.sparkzxl.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo菜单管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboMenuAdministrationOperations implements MenuAdministrationOperations {

    @DubboReference
    private MenuAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> routers(String appId, List<Long> roleIdList) {
        return delegate.routers(appId, roleIdList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> findMenuTreeList(String type, String code, String label) {
        return delegate.findMenuTreeList(type, code, label);
    }
}
