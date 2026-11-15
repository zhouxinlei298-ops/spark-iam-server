package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategorySaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DictCategory;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 数据字典类别 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Mapper
public interface DictCategoryConvert {

    DictCategoryConvert INSTANCE = Mappers.getMapper(DictCategoryConvert.class);

    /**
     * dictCategoryDto转换为DictCategory
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @return DictCategory
     */
    DictCategory convertDictCategory(DictCategoryDTO dictCategoryDto);

    /**
     * dictCategorySaveDto转换为DictCategory
     *
     * @param dictCategorySaveDto 数据字典类别保存对象
     * @return DictCategory
     */
    DictCategory convertDictCategory(DictCategorySaveDTO dictCategorySaveDto);

    /**
     * dictCategoryUpdateDto转换为DictCategory
     *
     * @param dictCategoryUpdateDto 数据字典类别更新对象
     * @return DictCategory
     */
    DictCategory convertDictCategory(DictCategoryUpdateDTO dictCategoryUpdateDto);

    /**
     * DictCategory转换为DictCategoryVO
     *
     * @param dictCategory 数据字典类别DTO对象
     * @return DictCategoryVO
     */
    DictCategoryVO convertDictCategoryVo(DictCategory dictCategory);

    /**
     * dictCategory列表转换为DictCategoryVO列表
     *
     * @param dictCategoryList 数据字典类别列表
     * @return List<DictCategoryVO>
     */
    List<DictCategoryVO> convertDictCategoryVoList(List<DictCategory> dictCategoryList);

    /**
     * 数据字典类别分页对象转换为DictCategoryVO分页对象
     *
     * @param dictCategoryPage 数据字典类别分页对象
     * @return Page<DictCategoryVO>
     */
    Page<DictCategoryVO> convertDictCategoryVoPage(Page<DictCategory> dictCategoryPage);
}
