package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 字典项 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Mapper
public interface DictConvert {

    DictConvert INSTANCE = Mappers.getMapper(DictConvert.class);

    /**
     * dictDto转换为Dict
     *
     * @param dictDto 字典项DTO对象
     * @return Dict
     */
    Dict convertDict(DictDTO dictDto);

    /**
     * dictSaveDto转换为Dict
     *
     * @param dictSaveDto 字典项保存对象
     * @return Dict
     */
    Dict convertDict(DictSaveDTO dictSaveDto);

    /**
     * dictUpdateDto转换为Dict
     *
     * @param dictUpdateDto 字典项更新对象
     * @return Dict
     */
    Dict convertDict(DictUpdateDTO dictUpdateDto);

    /**
     * Dict转换为DictVO
     *
     * @param dict 字典项DTO对象
     * @return DictVO
     */
    DictVO convertDictVo(Dict dict);

    /**
     * dict列表转换为DictVO列表
     *
     * @param dictList 字典项列表
     * @return List<DictVO>
     */
    List<DictVO> convertDictVoList(List<Dict> dictList);

    /**
     * 字典项分页对象转换为DictVO分页对象
     *
     * @param dictPage 字典项分页对象
     * @return Page<DictVO>
     */
    Page<DictVO> convertDictVoPage(Page<Dict> dictPage);
}
