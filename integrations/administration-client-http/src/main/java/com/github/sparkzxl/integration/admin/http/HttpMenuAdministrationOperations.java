package com.github.sparkzxl.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;

/**
 * HTTP菜单管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpMenuAdministrationOperations implements MenuAdministrationOperations {

    private static final TypeReference<List<MenuInfoTreeResult>> TREE =
            new TypeReference<List<MenuInfoTreeResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpMenuAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpMenuAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> routers(String appId, List<Long> roleIdList) {
        Map<String, Object> body = new HashMap<>();
        body.put("appId", appId);
        body.put("roleIdList", roleIdList);
        return executor.postForObject(AdministrationPaths.MENUS_ROUTERS, body, TREE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> findMenuTreeList(String type, String code, String label) {
        Map<String, Object> params = new HashMap<>();
        params.put("type", type);
        params.put("code", code);
        params.put("label", label);
        return executor.getForObject(AdministrationPaths.MENUS_TREE, TREE, params);
    }
}
