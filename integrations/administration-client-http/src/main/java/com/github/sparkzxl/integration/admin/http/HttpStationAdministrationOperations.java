package com.github.sparkzxl.integration.admin.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationWriteResult;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.StationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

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
    public StationWriteResult saveStation(StationSaveCommand command) {
        return StationWriteResult.of(executor.postForObject(AdministrationPaths.STATIONS_SAVE, command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationWriteResult updateStation(StationUpdateCommand command) {
        return StationWriteResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.STATIONS_UPDATE, "id", idOf(command)),
                command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationActionResult deleteStationById(Long id) {
        return StationActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.STATIONS_DELETE, "id", id),
                Boolean.class, null));
    }

    private static long idOf(StationUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("station update requires an id");
        }
        return command.getId();
    }
}
