package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 数据源配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
public interface DatasourceConfigService {


    /**
     * 数据源配置分页条件查询
     *
     * @param page                 分页入参
     * @param datasourceConfigDto 数据源配置DTO分页查询对象
     * @return Page<DatasourceConfigVO>
     */
    Page<DatasourceConfigVO> page(Page<DatasourceConfig> page, DatasourceConfigDTO datasourceConfigDto);


    /**
     * 数据源配置集合条件查询
     *
     * @param datasourceConfigDto 数据源配置DTO查询对象
     * @return List<DatasourceConfigVO>
     */
    List<DatasourceConfigVO> list(DatasourceConfigDTO datasourceConfigDto);


    /**
     * 根据id查询数据源配置
     *
     * @param id id
     * @return DatasourceConfigVO
     */
    DatasourceConfigVO getById(Long id);

    /**
     * 新增数据源配置
     *
     * @param datasourceConfigSaveDto 数据源配置新增DTO
     * @return boolean
     */
    boolean save(DatasourceConfigSaveDTO datasourceConfigSaveDto);


    /**
     * 修改数据源配置
     *
     * @param datasourceConfigUpdateDto 数据源配置修改DTO
     * @return boolean
     */
    boolean updateById(DatasourceConfigUpdateDTO datasourceConfigUpdateDto);


    /**
     * 根据id删除数据源配置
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
     * @param datasourceConfigDto 数据源配置导出DTO
     * @param response            http response
     */
    void exportData(DatasourceConfigDTO datasourceConfigDto, HttpServletResponse response);
}
