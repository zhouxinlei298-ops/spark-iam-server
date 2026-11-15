package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 岗位组 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
public interface StationGroupService {


    /**
     * 岗位组分页条件查询
     *
     * @param page             分页入参
     * @param stationGroupDto 岗位组DTO分页查询对象
     * @return Page<StationGroupVO>
     */
    Page<StationGroupVO> page(Page<StationGroup> page, StationGroupDTO stationGroupDto);


    /**
     * 岗位组集合条件查询
     *
     * @param stationGroupDto 岗位组DTO查询对象
     * @return List<StationGroupVO>
     */
    List<StationGroupVO> list(StationGroupDTO stationGroupDto);


    /**
     * 根据id查询岗位组
     *
     * @param id id
     * @return StationGroupVO
     */
    StationGroupVO getById(Long id);

    /**
     * 新增岗位组
     *
     * @param stationGroupSaveDto 岗位组新增DTO
     * @return boolean
     */
    boolean save(StationGroupSaveDTO stationGroupSaveDto);


    /**
     * 修改岗位组
     *
     * @param stationGroupUpdateDto 岗位组修改DTO
     * @return boolean
     */
    boolean updateById(StationGroupUpdateDTO stationGroupUpdateDto);


    /**
     * 根据id删除岗位组
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);


    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    Integer importExcel(MultipartFile multipartFile);


    /**
     * Excel导出
     *
     * @param stationGroupDto 岗位组导出DTO
     * @param response        http response
     */
    void exportData(StationGroupDTO stationGroupDto, HttpServletResponse response);
}
