package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 数据源配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Mapper
public interface DatasourceConfigConvert {

    DatasourceConfigConvert INSTANCE = Mappers.getMapper(DatasourceConfigConvert.class);

    /**
     * datasourceConfigDto转换为DatasourceConfig
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @return DatasourceConfig
     */
    DatasourceConfig convertDatasourceConfig(DatasourceConfigDTO datasourceConfigDto);

    /**
     * datasourceConfigSaveDto转换为DatasourceConfig
     *
     * @param datasourceConfigSaveDto 数据源配置保存对象
     * @return DatasourceConfig
     */
    DatasourceConfig convertDatasourceConfig(DatasourceConfigSaveDTO datasourceConfigSaveDto);

    /**
     * datasourceConfigUpdateDto转换为DatasourceConfig
     *
     * @param datasourceConfigUpdateDto 数据源配置更新对象
     * @return DatasourceConfig
     */
    DatasourceConfig convertDatasourceConfig(DatasourceConfigUpdateDTO datasourceConfigUpdateDto);

    /**
     * DatasourceConfig转换为DatasourceConfigVO
     *
     * @param datasourceConfig 数据源配置DTO对象
     * @return DatasourceConfigVO
     */
    DatasourceConfigVO convertDatasourceConfigVo(DatasourceConfig datasourceConfig);

    /**
     * datasourceConfig列表转换为DatasourceConfigVO列表
     *
     * @param datasourceConfigList 数据源配置列表
     * @return List<DatasourceConfigVO>
     */
    List<DatasourceConfigVO> convertDatasourceConfigVoList(List<DatasourceConfig> datasourceConfigList);

    /**
     * 数据源配置分页对象转换为DatasourceConfigVO分页对象
     *
     * @param datasourceConfigPage 数据源配置分页对象
     * @return Page<DatasourceConfigVO>
     */
    Page<DatasourceConfigVO> convertDatasourceConfigVoPage(Page<DatasourceConfig> datasourceConfigPage);
}
