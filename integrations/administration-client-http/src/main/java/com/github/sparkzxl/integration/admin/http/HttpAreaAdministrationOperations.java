package com.github.sparkzxl.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;

/**
 * HTTP区域管理操作。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpAreaAdministrationOperations implements AreaAdministrationOperations {

    private static final TypeReference<List<AreaResult>> AREA_LIST =
            new TypeReference<List<AreaResult>>() {
            };
    private static final TypeReference<List<AreaTreeResult>> AREA_TREE =
            new TypeReference<List<AreaTreeResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpAreaAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpAreaAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaResult> listAreas(AreaQuery query) {
        return executor.postForObject(AdministrationPaths.AREAS_LIST, query, AREA_LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaTreeResult> areaTree(AreaQuery query) {
        Map<String, Object> params = new HashMap<>();
        if (query != null) {
            if (query.getLevel() != null) {
                params.put("level", query.getLevel());
            }
            if (query.getStatus() != null) {
                params.put("status", query.getStatus());
            }
        }
        return executor.getForObject(AdministrationPaths.AREAS_TREE, AREA_TREE, params);
    }
}
