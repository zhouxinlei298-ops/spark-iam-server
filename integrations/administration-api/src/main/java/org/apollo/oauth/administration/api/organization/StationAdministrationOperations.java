package org.apollo.oauth.administration.api.organization;

import java.util.List;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;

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
     * @return 受影响行数
     */
    Long saveStation(StationSaveCommand command);

    /**
     * 更新岗位。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long updateStation(StationUpdateCommand command);

    /**
     * 删除岗位（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteStationById(Long id);

    /**
     * 查询岗位用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<UserResult> stationUserList(StationQuery query);
}
