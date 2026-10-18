package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import org.apollo.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import org.apollo.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.springframework.stereotype.Component;

/**
 * Dubbo字典管理操作。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboDictionaryAdministrationOperations implements DictionaryAdministrationOperations {

    @DubboReference
    private DictionaryAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        return delegate.listDictionaries(query);
    }

}
