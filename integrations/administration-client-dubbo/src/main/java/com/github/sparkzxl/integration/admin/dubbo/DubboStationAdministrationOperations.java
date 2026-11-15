package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationWriteResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.organization.StationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo岗位管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboStationAdministrationOperations implements StationAdministrationOperations {

    @DubboReference
    private StationAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<StationResult> pageStations(StationPageQuery query) {
        return delegate.pageStations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<StationResult> listStations(StationQuery query) {
        return delegate.listStations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationResult getStationById(Long id) {
        return delegate.getStationById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationWriteResult saveStation(StationSaveCommand command) {
        return delegate.saveStation(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationWriteResult updateStation(StationUpdateCommand command) {
        return delegate.updateStation(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationActionResult deleteStationById(Long id) {
        return delegate.deleteStationById(id);
    }

}
