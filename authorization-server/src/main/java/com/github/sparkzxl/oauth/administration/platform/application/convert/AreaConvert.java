package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaTree;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 地区表 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface AreaConvert {

    AreaConvert INSTANCE = Mappers.getMapper(AreaConvert.class);

    /**
     * areaDto转换为Area
     *
     * @param areaDto 地区表DTO对象
     * @return AreaResponse
     */
    Area convertArea(AreaDTO areaDto);

    /**
     * areaSaveDto转换为Area
     *
     * @param areaSaveDto 地区表保存对象
     * @return AreaResponse
     */
    Area convertArea(AreaSaveDTO areaSaveDto);

    /**
     * areaUpdateDto转换为Area
     *
     * @param areaUpdateDto 地区表更新对象
     * @return AreaResponse
     */
    Area convertArea(AreaUpdateDTO areaUpdateDto);

    /**
     * Area转换为AreaVO
     *
     * @param area 地区表DTO对象
     * @return AreaVO
     */
    AreaVO convertAreaVo(Area area);

    /**
     * area列表转换为AreaVO列表
     *
     * @param areaList 地区表列表
     * @return List<AreaVO>
     */
    List<AreaVO> convertAreaVoList(List<Area> areaList);

    /**
     * 地区表分页对象转换为AreaVO分页对象
     *
     * @param page 地区表分页对象
     * @return Page<AreaVO>
     */
    Page<AreaVO> convertAreaVoPage(Page<Area> page);

    /**
     * 地区To地区树。
     *
     * @param area 地区参数
     * @return 处理结果
     */
    @Mapping(source = "value", target = "id")
    @Mapping(source = "label", target = "label")
    @Mapping(source = "pid", target = "parentId")
    AreaTree areaToAreaTree(Area area);

    /**
     * 转换地区树。
     *
     * @param areaList 地区列表
     * @return 结果列表，无匹配记录时为空
     */
    List<AreaTree> convertAreaTree(List<Area> areaList);
}
