package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;

/**
 * HTTP平台管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpPlatformAdministrationOperations implements PlatformAdministrationOperations {

    private static final TypeReference<List<DictionaryEntryResult>> DICT_LIST =
            new TypeReference<List<DictionaryEntryResult>>() {
            };
    private static final TypeReference<List<AreaResult>> AREA_LIST =
            new TypeReference<List<AreaResult>>() {
            };
    private static final TypeReference<List<AreaTreeResult>> AREA_TREE =
            new TypeReference<List<AreaTreeResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpPlatformAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpPlatformAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        return executor.postForObject(AdministrationPaths.DICTIONARIES_LIST, query, DICT_LIST);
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
