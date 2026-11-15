package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;

/**
 * <p>
 * 字典项 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
public interface DictRepository extends SuperCacheService<Dict> {

    /**
     * 批量保存字典项，并按字典类别失效缓存
     *
     * @param dictList 字典项列表
     * @return boolean
     */
    boolean batchSave(List<Dict> dictList);

    /**
     * 根据数据字典类别查询数据字典项列表
     *
     * @param dataType 字典类别
     * @return List<Dict>
     */
    List<Dict> listByDataType(String dataType);

    /**
     * 根据字典类别删除数据字典
     *
     * @param dataType 字典类别
     */
    void removeByDataType(String dataType);

    /**
     * 根据ID删除字典项
     *
     * @param id 字典项
     * @return boolean
     */
    boolean deleteById(Long id);
}
