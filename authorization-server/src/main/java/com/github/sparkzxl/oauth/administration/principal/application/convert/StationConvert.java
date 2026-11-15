package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 岗位信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface StationConvert {

    StationConvert INSTANCE = Mappers.getMapper(StationConvert.class);

    /**
     * stationDto转换为Station
     *
     * @param stationDto 岗位信息DTO对象
     * @return Station
     */
    Station convertStation(StationDTO stationDto);

    /**
     * stationSaveDto转换为Station
     *
     * @param stationSaveDto 岗位信息保存对象
     * @return Station
     */
    Station convertStation(StationSaveDTO stationSaveDto);

    /**
     * stationUpdateDto转换为Station
     *
     * @param stationUpdateDto 岗位信息更新对象
     * @return Station
     */
    Station convertStation(StationUpdateDTO stationUpdateDto);

    /**
     * Station转换为StationVO
     *
     * @param station 岗位信息DTO对象
     * @return StationVO
     */
    StationVO convertStationVo(Station station);

    /**
     * station列表转换为StationVO列表
     *
     * @param stationList 岗位信息列表
     * @return List<StationVO>
     */
    List<StationVO> convertStationVoList(List<Station> stationList);

    /**
     * 岗位信息分页对象转换为StationVO分页对象
     *
     * @param page 岗位信息分页对象
     * @return Page<StationVO>
     */
    Page<StationVO> convertStationVoPage(Page<Station> page);

    /**
     * 转换岗位信息。
     *
     * @param station 岗位参数
     * @return 处理结果
     */
    StationInfo convertStationInfo(Station station);

    /**
     * 转换岗位信息列表。
     *
     * @param stationList 岗位列表
     * @return 结果列表，无匹配记录时为空
     */
    List<StationInfo> convertStationInfoList(List<Station> stationList);

}
