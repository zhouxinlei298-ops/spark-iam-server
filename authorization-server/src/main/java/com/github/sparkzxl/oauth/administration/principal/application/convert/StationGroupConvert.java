package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 岗位组 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
@Mapper
public interface StationGroupConvert {

    StationGroupConvert INSTANCE = Mappers.getMapper(StationGroupConvert.class);

    /**
     * stationGroupDto转换为StationGroup
     *
     * @param stationGroupDto 岗位组DTO对象
     * @return StationGroup
     */
    StationGroup convertStationGroup(StationGroupDTO stationGroupDto);

    /**
     * stationGroupSaveDto转换为StationGroup
     *
     * @param stationGroupSaveDto 岗位组保存对象
     * @return StationGroup
     */
    StationGroup convertStationGroup(StationGroupSaveDTO stationGroupSaveDto);

    /**
     * stationGroupUpdateDto转换为StationGroup
     *
     * @param stationGroupUpdateDto 岗位组更新对象
     * @return StationGroup
     */
    StationGroup convertStationGroup(StationGroupUpdateDTO stationGroupUpdateDto);

    /**
     * StationGroup转换为StationGroupVO
     *
     * @param stationGroup 岗位组DTO对象
     * @return StationGroupVO
     */
    StationGroupVO convertStationGroupVo(StationGroup stationGroup);

    /**
     * stationGroup列表转换为StationGroupVO列表
     *
     * @param stationGroupList 岗位组列表
     * @return List<StationGroupVO>
     */
    List<StationGroupVO> convertStationGroupVoList(List<StationGroup> stationGroupList);

    /**
     * 岗位组分页对象转换为StationGroupVO分页对象
     *
     * @param stationGroupPage 岗位组分页对象
     * @return Page<StationGroupVO>
     */
    Page<StationGroupVO> convertStationGroupVoPage(Page<StationGroup> stationGroupPage);
}
