package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.organization.StationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.StationPageQuery;
import org.apollo.oauth.administration.api.organization.StationQuery;
import org.apollo.oauth.administration.api.organization.StationResult;
import org.apollo.oauth.administration.api.organization.StationSaveCommand;
import org.apollo.oauth.administration.api.organization.StationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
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
    public Long saveStation(StationSaveCommand command) {
        return delegate.saveStation(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateStation(StationUpdateCommand command) {
        return delegate.updateStation(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteStationById(Long id) {
        return delegate.deleteStationById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> stationUserList(StationQuery query) {
        return delegate.stationUserList(query);
    }
}
