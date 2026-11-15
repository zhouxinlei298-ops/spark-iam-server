package com.github.sparkzxl.integration.admin.api.principal.organization;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.StationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.StationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.StationResult;

import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * 岗位管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface StationAdministrationOperations {

    /**
     * 分页岗位。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<StationResult> pageStations(StationPageQuery query);

    /**
     * 查询岗位列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<StationResult> listStations(StationQuery query);

    /**
     * 获取岗位（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    StationResult getStationById(Long id);

    /**
     * 保存岗位。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    StationWriteResult saveStation(StationSaveCommand command);

    /**
     * 更新岗位。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    StationWriteResult updateStation(StationUpdateCommand command);

    /**
     * 删除岗位（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    StationActionResult deleteStationById(Long id);

}
