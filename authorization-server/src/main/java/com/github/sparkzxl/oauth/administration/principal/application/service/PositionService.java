package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Position;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 职位信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
public interface PositionService {


    /**
     * 职位信息分页条件查询
     *
     * @param page         分页入参
     * @param positionDto 职位信息DTO分页查询对象
     * @return Page<PositionVO>
     */
    Page<PositionVO> page(Page<Position> page, PositionDTO positionDto);


    /**
     * 职位信息集合条件查询
     *
     * @param positionDto 职位信息DTO查询对象
     * @return List<PositionVO>
     */
    List<PositionVO> list(PositionDTO positionDto);


    /**
     * 根据id查询职位信息
     *
     * @param id id
     * @return PositionVO
     */
    PositionVO getById(Long id);

    /**
     * 新增职位信息
     *
     * @param positionSaveDto 职位信息新增DTO
     * @return boolean
     */
    boolean save(PositionSaveDTO positionSaveDto);

    /**
     * 修改职位信息
     *
     * @param positionUpdateDto 职位信息修改DTO
     * @return boolean
     */
    boolean updateById(PositionUpdateDTO positionUpdateDto);

    /**
     * 根据id删除职位信息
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
     * @param positionDto 职位信息导出DTO
     * @param response    http response
     */
    void exportData(PositionDTO positionDto, HttpServletResponse response);
}
