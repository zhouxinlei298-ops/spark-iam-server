package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.DictConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeDictionaryPolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 字典项 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DictServiceImpl implements DictService {

    private final DictRepository dictRepository;

    /**
     * 分页条件查询
     *
     * @param dictDto 字典项DTO对象
     * @param page 分页入参
     * @return Page<DictVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public Page<DictVO> page(Page<Dict> page, DictDTO dictDto) {
        queryPageCheck(dictDto);
        Dict dict = convertPageQueryDict(dictDto);
        QueryWrapper<Dict> queryWrapper = buildPageQueryWrapper(dict, dictDto);
        Page<Dict> dictPage = dictRepository.page(page, queryWrapper);
        return enhancePageResult(convertDictVoPage(dictPage));
    }

    /**
     * 分页条件检查
     *
     * @param dictDto 字典项DTO对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void queryPageCheck(DictDTO dictDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param dictDto 字典项DTO对象
     * @return Dict
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Dict convertPageQueryDict(DictDTO dictDto) {
        return DictConvert.INSTANCE.convertDict(dictDto);
    }

    /**
     * 构建分页查询条件。
     *
     * <p>实体 wrapper 会对实体上所有非空字段做等值匹配，而管理端的「数据编码 / 数据名称」是搜索框语义
     * （输入片段即可命中），所以这里先把实体上的这两个字段清空，再用 LIKE 追加模糊条件。
     * 否则会生成 {@code data_code = 'cit' AND data_code LIKE '%cit%'} 这种永远查不到数据的组合。</p>
     *
     * <p>dataType 为空串时按「不过滤」处理，这样「全部类型」不会退化成 {@code data_type = ''}。</p>
     *
     * <p>同时补上稳定排序：分页查询没有 ORDER BY 时，MySQL 在不同页之间可能返回重复或漏掉的记录。</p>
     *
     * @param dict 字典项（仅承载 dataType / status 等需要等值匹配的字段）
     * @param dictDto 字典项查询条件
     * @return QueryWrapper<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private QueryWrapper<Dict> buildPageQueryWrapper(Dict dict, DictDTO dictDto) {
        // 空串视为「不过滤」：管理端「全部类型」会把 dataType 传成空串，实体等值匹配会查成 data_type = ''
        dict.setDataType(StringUtils.trimToNull(dict.getDataType()));
        // 编码/名称走 LIKE 模糊匹配，必须同时清掉实体上的等值条件（否则 = 与 LIKE 叠加会查不到）
        dict.setDataCode(null);
        dict.setDataName(null);
        QueryWrapper<Dict> queryWrapper = new QueryWrapper<>(dict);
        queryWrapper.lambda()
                .like(StringUtils.isNotBlank(dictDto.getDataCode()), Dict::getDataCode, StringUtils.trimToNull(dictDto.getDataCode()))
                .like(StringUtils.isNotBlank(dictDto.getDataName()), Dict::getDataName, StringUtils.trimToNull(dictDto.getDataName()))
                .orderByAsc(Dict::getSort)
                .orderByAsc(Dict::getId);
        return queryWrapper;
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param dictVoPage 分页显示VO
     * @return Page<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Page<DictVO> enhancePageResult(Page<DictVO> dictVoPage) {
        dictVoPage.getRecords().forEach(dictVO -> {
        });
        return dictVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Page<DictVO> convertDictVoPage(Page<Dict> page) {
        return DictConvert.INSTANCE.convertDictVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param dictDto 字典项DTO对象
     * @return List<DictVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public List<DictVO> list(DictDTO dictDto) {
        queryListCheck(dictDto);
        Dict dict = convertDictListQuery(dictDto);
        QueryWrapper<Dict> queryWrapper = buildListQueryWrapper(dict, dictDto);
        List<Dict> dictList = dictRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<DictVO> dictVoList = convertDictVoList(dictList);
        return enhanceListResult(dictVoList);
    }

    /**
     * 集合条件检查
     *
     * @param dictDto 字典项DTO对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void queryListCheck(DictDTO dictDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param dictDto 字典项DTO对象
     * @return Page<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Dict convertDictListQuery(DictDTO dictDto) {
        return DictConvert.INSTANCE.convertDict(dictDto);
    }

    /**
     * 构建列表查询条件。
     *
     * <p>与分页查询保持一致：编码 / 名称走 LIKE 模糊匹配，其余字段沿用实体等值匹配，
     * 并保留既有的 sort 升序排序。</p>
     *
     * @param dict 字典项（仅承载 dataType / status 等需要等值匹配的字段）
     * @param dictDto 字典项查询条件
     * @return QueryWrapper<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private QueryWrapper<Dict> buildListQueryWrapper(Dict dict, DictDTO dictDto) {
        dict.setDataType(StringUtils.trimToNull(dict.getDataType()));
        // 编码/名称走 LIKE 模糊匹配，必须同时清掉实体上的等值条件（否则 = 与 LIKE 叠加会查不到）
        dict.setDataCode(null);
        dict.setDataName(null);
        QueryWrapper<Dict> queryWrapper = new QueryWrapper<>(dict);
        queryWrapper.lambda()
                .like(StringUtils.isNotBlank(dictDto.getDataCode()), Dict::getDataCode, StringUtils.trimToNull(dictDto.getDataCode()))
                .like(StringUtils.isNotBlank(dictDto.getDataName()), Dict::getDataName, StringUtils.trimToNull(dictDto.getDataName()))
                .orderByAsc(Dict::getSort);
        return queryWrapper;
    }

    /**
     * 列表显示模型转换
     *
     * @param dictList 字典项列表
     * @return List<DictVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    public List<DictVO> convertDictVoList(List<Dict> dictList) {
        return DictConvert.INSTANCE.convertDictVoList(dictList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param dictVoList 字典项VO列表
     * @return List<Dict>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private List<DictVO> enhanceListResult(List<DictVO> dictVoList) {
        dictVoList.forEach(dictVO -> {
        });
        return dictVoList;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictVO> listByDataType(String dataType) {
        List<Dict> dictList = dictRepository.listByDataType(dataType);
        List<DictVO> dictVoList = convertDictVoList(dictList);
        return enhanceListResult(dictVoList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, List<DictVO>> listByDataTypes(List<String> dataTypes) {
        Map<String, List<DictVO>> dictMap = new LinkedHashMap<>();
        if (dataTypes == null || dataTypes.isEmpty()) {
            return dictMap;
        }
        dataTypes.stream()
                .filter(StringUtils::isNotBlank)
                .distinct()
                .forEach(dataType -> dictMap.put(dataType, listByDataType(dataType)));
        return dictMap;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return DictVO
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public DictVO getById(Long id) {
        Dict dict = dictRepository.getByIdCache(id);
        DictVO dictVo = convertDictVo(dict);
        return enhanceResult(dictVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param dict 字典项
     * @return DictVO
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictVO convertDictVo(Dict dict) {
        return DictConvert.INSTANCE.convertDictVo(dict);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param dictVO 字典项VO
     * @return Dict
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictVO enhanceResult(DictVO dictVO) {
        return dictVO;
    }

    /**
     * 新增字典项
     *
     * @param dictSaveDto 字典项新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(DictSaveDTO dictSaveDto) {
        saveCheck(dictSaveDto);
        Dict dict = convertDictSaveModel(dictSaveDto);
        return dictRepository.save(dict);
    }

    /**
     * 批量新增字典项
     *
     * @param batchSaveDto 字典项批量新增对象
     * @return boolean
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean batchSave(DictBatchSaveDTO batchSaveDto) {
        List<DictSaveDTO> dictSaveDtoList = batchSaveDto.getDictList();
        if (dictSaveDtoList == null || dictSaveDtoList.isEmpty()) {
            return false;
        }
        List<Dict> dictList = dictSaveDtoList.stream()
                .peek(this::saveCheck)
                .map(this::convertDictSaveModel)
                .collect(Collectors.toList());
        return dictRepository.batchSave(dictList);
    }

    /**
     * 保存检查
     *
     * @param dictSaveDto 字典项保存Dto
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void saveCheck(DictSaveDTO dictSaveDto) {
        OssPurposeDictionaryPolicy.assertCreatable(dictSaveDto.getDataType());
        if (StringUtils.isEmpty(dictSaveDto.getParentId())) {
            dictSaveDto.setParentId("system");
        }
        if (ObjectUtils.isEmpty(dictSaveDto.getSort())) {
            dictSaveDto.setSort(1);
        }
    }

    /**
     * 新增模型转换
     *
     * @param dictSaveDto 字典项保存Dto
     * @return Dict
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Dict convertDictSaveModel(DictSaveDTO dictSaveDto) {
        return DictConvert.INSTANCE.convertDict(dictSaveDto);
    }

    /**
     * 修改字典项
     *
     * @param dictUpdateDto 字典项修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(DictUpdateDTO dictUpdateDto) {
        updateCheck(dictUpdateDto);
        Dict dict = convertUpdateDictModel(dictUpdateDto);
        return dictRepository.updateById(dict);
    }

    /**
     * 更新检查
     *
     * @param dictUpdateDto 字典项更新对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void updateCheck(DictUpdateDTO dictUpdateDto) {
        ArgumentAssert.notNull(dictUpdateDto.getId(), "字典项不能Id为空");
    }

    /**
     * 修改模型转换
     *
     * @param dictUpdateDto 字典项更新对象
     * @return Dict
     * @author zhouxinlei
     * @since 2024-01-26
     */
    public Dict convertUpdateDictModel(DictUpdateDTO dictUpdateDto) {
        ArgumentAssert.notNull(dictUpdateDto.getId(), "ID不能为空");
        return DictConvert.INSTANCE.convertDict(dictUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return dictRepository.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param dictDto  字典项导出DTO
     * @param response http response
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public void exportData(DictDTO dictDto, HttpServletResponse response) {

    }
}
