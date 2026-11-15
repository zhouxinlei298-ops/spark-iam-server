package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictBatchSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 字典项 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
public interface DictService {


    /**
     * 字典项分页条件查询
     *
     * @param page     分页入参
     * @param dictDto 字典项DTO分页查询对象
     * @return Page<DictVO>
     */
    Page<DictVO> page(Page<Dict> page, DictDTO dictDto);


    /**
     * 字典项集合条件查询
     *
     * @param dictDto 字典项DTO查询对象
     * @return List<DictVO>
     */
    List<DictVO> list(DictDTO dictDto);

    /**
     * 根据数据类型查询字典项
     *
     * @param dataType 字典类别
     * @return List<DictVO>
     */
    List<DictVO> listByDataType(String dataType);

    /**
     * 根据多个数据类型分组查询字典项
     *
     * @param dataTypes 字典类别集合
     * @return dataType -> List<DictVO>
     */
    Map<String, List<DictVO>> listByDataTypes(List<String> dataTypes);


    /**
     * 根据id查询字典项
     *
     * @param id id
     * @return DictVO
     */
    DictVO getById(Long id);

    /**
     * 新增字典项
     *
     * @param dictSaveDto 字典项新增DTO
     * @return boolean
     */
    boolean save(DictSaveDTO dictSaveDto);

    /**
     * 批量新增字典项
     *
     * @param batchSaveDto 字典项批量新增DTO
     * @return boolean
     */
    boolean batchSave(DictBatchSaveDTO batchSaveDto);

    /**
     * 修改字典项
     *
     * @param dictUpdateDto 字典项修改DTO
     * @return boolean
     */
    boolean updateById(DictUpdateDTO dictUpdateDto);


    /**
     * 根据id删除字典项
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
     * @param dictDto  字典项导出DTO
     * @param response http response
     */
    void exportData(DictDTO dictDto, HttpServletResponse response);
}
