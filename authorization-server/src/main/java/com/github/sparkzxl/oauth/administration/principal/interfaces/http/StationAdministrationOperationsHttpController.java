package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationWriteResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.StationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.github.sparkzxl.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 岗位管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class StationAdministrationOperationsHttpController {

    private final StationAdministrationOperations operations;

    /**
     * 分页岗位。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/stations:page")
    public PageResult<StationResult> pageStations(@RequestBody StationPageQuery query) {
        return operations.pageStations(query);
    }

    /**
     * 查询岗位列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/stations:list")
    public List<StationResult> listStations(@RequestBody StationQuery query) {
        return operations.listStations(query);
    }

    /**
     * 获取岗位（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/stations/{id}")
    public StationResult getStationById(@PathVariable Long id) {
        return operations.getStationById(id);
    }

    /**
     * 保存岗位。
     *
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/stations")
    public Long saveStation(@RequestBody StationSaveCommand command) {
        StationWriteResult result = operations.saveStation(command);
        return result == null ? null : result.getId();
    }

    /**
     * 更新岗位。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/stations/{id}")
    public Long updateStation(@PathVariable Long id, @RequestBody StationUpdateCommand command) {
        bindPathId(id, command, StationUpdateCommand::getId, StationUpdateCommand::setId, "station update");
        StationWriteResult result = operations.updateStation(command);
        return result == null ? null : result.getId();
    }

    /**
     * 删除岗位（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/stations/{id}")
    public Boolean deleteStationById(@PathVariable Long id) {
        StationActionResult result = operations.deleteStationById(id);
        return result == null ? null : result.getSuccess();
    }

}
