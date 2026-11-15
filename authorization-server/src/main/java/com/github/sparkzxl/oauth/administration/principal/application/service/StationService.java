package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;

/**
 * <p>
 * 岗位信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface StationService {

    /**
     * 岗位信息分页条件查询
     *
     * @param page        分页入参
     * @param stationDto 岗位信息DTO分页查询对象
     * @return Page<StationVO>
     */
    Page<StationVO> page(Page<Station> page, StationDTO stationDto);

    /**
     * 岗位信息集合条件查询
     *
     * @param stationDto 岗位信息DTO查询对象
     * @return List<StationVO>
     */
    List<StationVO> list(StationDTO stationDto);

    /**
     * 查询岗位普通管理展示列表。
     *
     * @param stationDto 岗位查询对象
     * @return 岗位展示列表，最多返回 500 条主记录
     */
    List<StationVO> listForManagement(StationDTO stationDto);

    /**
     * 根据id查询岗位信息
     *
     * @param id id
     * @return StationVO
     */
    StationVO getById(Long id);

    /**
     * 新增岗位信息
     *
     * @param stationSaveDto 岗位信息新增DTO
     * @return Long
     */
    Long save(StationSaveDTO stationSaveDto);

    /**
     * 修改岗位信息
     *
     * @param stationUpdateDto 岗位信息修改DTO
     * @return Long
     */
    Long updateById(StationUpdateDTO stationUpdateDto);

    /**
     * 根据id删除岗位信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);

}
