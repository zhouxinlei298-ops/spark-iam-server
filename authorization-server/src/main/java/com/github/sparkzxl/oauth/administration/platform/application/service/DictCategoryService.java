package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategorySaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DictCategory;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 数据字典类别 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
public interface DictCategoryService {


    /**
     * 数据字典类别分页条件查询
     *
     * @param page             分页入参
     * @param dictCategoryDto 数据字典类别DTO分页查询对象
     * @return Page<DictCategoryVO>
     */
    Page<DictCategoryVO> page(Page<DictCategory> page, DictCategoryDTO dictCategoryDto);


    /**
     * 数据字典类别集合条件查询
     *
     * @param dictCategoryDto 数据字典类别DTO查询对象
     * @return List<DictCategoryVO>
     */
    List<DictCategoryVO> list(DictCategoryDTO dictCategoryDto);


    /**
     * 根据id查询数据字典类别
     *
     * @param id id
     * @return DictCategoryVO
     */
    DictCategoryVO getById(Long id);

    /**
     * 新增数据字典类别
     *
     * @param dictCategorySaveDto 数据字典类别新增DTO
     * @return boolean
     */
    boolean save(DictCategorySaveDTO dictCategorySaveDto);


    /**
     * 修改数据字典类别
     *
     * @param dictCategoryUpdateDto 数据字典类别修改DTO
     * @return boolean
     */
    boolean updateById(DictCategoryUpdateDTO dictCategoryUpdateDto);


    /**
     * 根据id删除数据字典类别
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
     * @param dictCategoryDto 数据字典类别导出DTO
     * @param response        http response
     */
    void exportData(DictCategoryDTO dictCategoryDto, HttpServletResponse response);
}
