package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;
import org.springframework.stereotype.Component;

/**
 * Dubbo平台管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboPlatformAdministrationOperations implements PlatformAdministrationOperations {

    @DubboReference
    private PlatformAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        return delegate.listDictionaries(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaResult> listAreas(AreaQuery query) {
        return delegate.listAreas(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaTreeResult> areaTree(AreaQuery query) {
        return delegate.areaTree(query);
    }
}
