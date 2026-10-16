package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.organization.application.model.StationDTO;
import org.apollo.oauth.administration.organization.application.model.StationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.StationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.StationVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.Station;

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
     * @param stationDto: 岗位信息DTO分页查询对象
     * @return Page<StationVO>
     */
    Page<StationVO> page(Page<Station> page, StationDTO stationDto);


    /**
     * 岗位信息集合条件查询
     *
     * @param stationDto: 岗位信息DTO查询对象
     * @return List<StationVO>
     */
    List<StationVO> list(StationDTO stationDto);

    /** 普通管理展示列表，最多返回500条主记录。 */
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

    /**
     * 岗位用户列表查询
     *
     * @param stationDto 岗位信息DTO对象
     * @return List<UserVO>
     */
    List<UserVO> stationUserList(StationDTO stationDto);
}
