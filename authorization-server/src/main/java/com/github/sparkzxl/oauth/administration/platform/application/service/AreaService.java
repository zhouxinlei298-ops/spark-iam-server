package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaTree;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;

/**
 * <p>
 * 地区表 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface AreaService {


    /**
     * 地区表分页条件查询
     *
     * @param page     分页入参
     * @param areaDto 地区表DTO分页查询对象
     * @return Page<AreaVO>
     */
    Page<AreaVO> page(Page<Area> page, AreaDTO areaDto);


    /**
     * 地区表集合条件查询
     *
     * @param areaDto 地区表DTO查询对象
     * @return List<AreaVO>
     */
    List<AreaVO> list(AreaDTO areaDto);

    /**
     * 查询地区普通管理展示列表。
     *
     * @param areaDto 地区查询对象
     * @return 地区展示列表，最多返回 500 条主记录
     */
    List<AreaVO> listForManagement(AreaDTO areaDto);


    /**
     * 根据id查询地区表
     *
     * @param id id
     * @return AreaVO
     */
    AreaVO getById(Long id);

    /**
     * 根据地区编码查询地区信息
     *
     * @param id 地区编码
     * @return AreaVO
     */
    AreaVO getAreaByCode(String id);

    /**
     * 新增地区表
     *
     * @param areaSaveDto 地区表新增DTO
     * @return boolean
     */
    boolean save(AreaSaveDTO areaSaveDto);


    /**
     * 修改地区表
     *
     * @param areaUpdateDto 地区表修改DTO
     * @return boolean
     */
    boolean updateById(AreaUpdateDTO areaUpdateDto);


    /**
     * 根据id删除地区表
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
     * 地区tree列表
     *
     * @param areaDto 地区DTO
     * @return List<AreaTree>
     */
    List<AreaTree> areaTreeList(AreaDTO areaDto);

    /**
     * 实时保存地区
     *
     * @param subDistrict 设置显示下级行政区级数（行政区级别包括：国家、省/直辖市、市、区/县、乡镇/街道多级数据） 可选值：0、1、2、3等数字，并以此类推
     * @return boolean
     */
    boolean saveActiveArea(Integer subDistrict);

}
