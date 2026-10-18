package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.organization.result.StationActionResult;
import org.apollo.integration.admin.api.principal.organization.result.StationWriteResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.organization.StationAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.query.StationPageQuery;
import org.apollo.integration.admin.api.principal.organization.query.StationQuery;
import org.apollo.integration.admin.api.principal.organization.result.StationResult;
import org.apollo.integration.admin.api.principal.organization.command.StationSaveCommand;
import org.apollo.integration.admin.api.principal.organization.command.StationUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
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
