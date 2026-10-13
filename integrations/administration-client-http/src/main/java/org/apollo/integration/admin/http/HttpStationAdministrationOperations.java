package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.organization.StationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.StationPageQuery;
import org.apollo.oauth.administration.api.organization.StationQuery;
import org.apollo.oauth.administration.api.organization.StationResult;
import org.apollo.oauth.administration.api.organization.StationSaveCommand;
import org.apollo.oauth.administration.api.organization.StationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP岗位管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpStationAdministrationOperations implements StationAdministrationOperations {

    private static final TypeReference<PageResult<StationResult>> PAGE =
            new TypeReference<PageResult<StationResult>>() {
            };
    private static final TypeReference<List<StationResult>> LIST =
            new TypeReference<List<StationResult>>() {
            };
    private static final TypeReference<List<UserResult>> USER_LIST =
            new TypeReference<List<UserResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpStationAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpStationAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<StationResult> pageStations(StationPageQuery query) {
        return executor.postForObject(AdministrationPaths.STATIONS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<StationResult> listStations(StationQuery query) {
        return executor.postForObject(AdministrationPaths.STATIONS_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationResult getStationById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.STATIONS_BY_ID, "id", id),
                StationResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveStation(StationSaveCommand command) {
        return executor.postForObject(AdministrationPaths.STATIONS_SAVE, command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateStation(StationUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.STATIONS_UPDATE, "id", idOf(command)),
                command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteStationById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.STATIONS_DELETE, "id", id),
                Boolean.class, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> stationUserList(StationQuery query) {
        return executor.postForObject(AdministrationPaths.STATIONS_USERS, query, USER_LIST);
    }

    private static long idOf(StationUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("station update requires an id");
        }
        return command.getId();
    }
}
