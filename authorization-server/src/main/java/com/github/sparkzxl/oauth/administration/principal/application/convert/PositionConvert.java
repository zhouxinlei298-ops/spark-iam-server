package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Position;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 职位信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
@Mapper
public interface PositionConvert {

    PositionConvert INSTANCE = Mappers.getMapper(PositionConvert.class);

    /**
     * positionDto转换为Position
     *
     * @param positionDto 职位信息DTO对象
     * @return Position
     */
    Position convertPosition(PositionDTO positionDto);

    /**
     * positionSaveDto转换为Position
     *
     * @param positionSaveDto 职位信息保存对象
     * @return Position
     */
    Position convertPosition(PositionSaveDTO positionSaveDto);

    /**
     * positionUpdateDto转换为Position
     *
     * @param positionUpdateDto 职位信息更新对象
     * @return Position
     */
    Position convertPosition(PositionUpdateDTO positionUpdateDto);

    /**
     * Position转换为PositionVO
     *
     * @param position 职位信息DTO对象
     * @return PositionVO
     */
    PositionVO convertPositionVo(Position position);

    /**
     * position列表转换为PositionVO列表
     *
     * @param positionList 职位信息列表
     * @return List<PositionVO>
     */
    List<PositionVO> convertPositionVoList(List<Position> positionList);

    /**
     * 职位信息分页对象转换为PositionVO分页对象
     *
     * @param positionPage 职位信息分页对象
     * @return Page<PositionVO>
     */
    Page<PositionVO> convertPositionVoPage(Page<Position> positionPage);
}
