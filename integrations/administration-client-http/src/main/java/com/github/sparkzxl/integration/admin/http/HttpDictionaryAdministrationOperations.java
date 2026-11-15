package com.github.sparkzxl.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;

/**
 * HTTP字典管理操作。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpDictionaryAdministrationOperations implements DictionaryAdministrationOperations {

    private static final TypeReference<List<DictionaryEntryResult>> DICT_LIST =
            new TypeReference<List<DictionaryEntryResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpDictionaryAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpDictionaryAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        return executor.postForObject(AdministrationPaths.DICTIONARIES_LIST, query, DICT_LIST);
    }

}
