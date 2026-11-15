package com.github.sparkzxl.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import org.springframework.stereotype.Component;

/**
 * Dubbo区域管理操作。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboAreaAdministrationOperations implements AreaAdministrationOperations {

    @DubboReference
    private AreaAdministrationOperations delegate;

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
