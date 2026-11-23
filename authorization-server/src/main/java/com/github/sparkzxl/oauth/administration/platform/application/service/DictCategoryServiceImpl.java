package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.DictCategoryConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategorySaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryVO;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeDictionaryPolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictCategoryRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DictCategory;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.DictDataTypeCacheKeyBuilder;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 数据字典类别 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DictCategoryServiceImpl implements DictCategoryService {

    private final DictCategoryRepository dictCategoryRepository;
    private final DictRepository dictRepository;

    /**
     * 分页条件查询
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @param page 分页入参
     * @return Page<DictCategoryVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public Page<DictCategoryVO> page(Page<DictCategory> page, DictCategoryDTO dictCategoryDto) {
        queryPageCheck(dictCategoryDto);
        DictCategory dictCategory = convertPageQueryDictCategory(dictCategoryDto);
        QueryWrapper<DictCategory> queryWrapper = new QueryWrapper<>(dictCategory);
        buildPageQueryWrapper(dictCategory, queryWrapper);
        Page<DictCategory> dictCategoryPage = dictCategoryRepository.page(page, queryWrapper);
        return enhancePageResult(convertDictCategoryVoPage(dictCategoryPage));
    }

    /**
     * 分页条件检查
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void queryPageCheck(DictCategoryDTO dictCategoryDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @return DictCategory
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictCategory convertPageQueryDictCategory(DictCategoryDTO dictCategoryDto) {
        return DictCategoryConvert.INSTANCE.convertDictCategory(dictCategoryDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param dictCategory 数据字典类别
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void buildPageQueryWrapper(DictCategory dictCategory, QueryWrapper<DictCategory> queryWrapper) {
        // 与 list 同语义：按创建时间倒序、id 兜底
        queryWrapper.lambda().orderByDesc(DictCategory::getCreatedAt).orderByDesc(DictCategory::getId);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param dictCategoryVoPage 分页显示VO
     * @return Page<DictCategory>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Page<DictCategoryVO> enhancePageResult(Page<DictCategoryVO> dictCategoryVoPage) {
        dictCategoryVoPage.getRecords().forEach(dictCategoryVO -> {
        });
        return dictCategoryVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<DictCategory>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private Page<DictCategoryVO> convertDictCategoryVoPage(Page<DictCategory> page) {
        return DictCategoryConvert.INSTANCE.convertDictCategoryVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @return List<DictCategoryVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public List<DictCategoryVO> list(DictCategoryDTO dictCategoryDto) {
        queryListCheck(dictCategoryDto);
        DictCategory dictCategory = convertDictCategoryListQuery(dictCategoryDto);
        QueryWrapper<DictCategory> queryWrapper = new QueryWrapper<>();
        buildListQueryWrapper(dictCategory, queryWrapper);
        List<DictCategory> dictCategoryList = dictCategoryRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<DictCategoryVO> dictCategoryVoList = convertDictCategoryVoList(dictCategoryList);
        return enhanceListResult(dictCategoryVoList);
    }

    /**
     * 集合条件检查
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void queryListCheck(DictCategoryDTO dictCategoryDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param dictCategoryDto 数据字典类别DTO对象
     * @return Page<DictCategory>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictCategory convertDictCategoryListQuery(DictCategoryDTO dictCategoryDto) {
        return DictCategoryConvert.INSTANCE.convertDictCategory(dictCategoryDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param dictCategory 数据字典类别
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void buildListQueryWrapper(DictCategory dictCategory, QueryWrapper<DictCategory> queryWrapper) {
        queryWrapper.lambda().like(StringUtils.isNotEmpty(dictCategory.getName()), DictCategory::getName, dictCategory.getName());
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(dictCategory.getCode()), DictCategory::getCode, dictCategory.getCode());
        // 管理端类型列表按创建时间倒序：新建类型置顶便于核对；id 兜底同批写入的稳定序
        queryWrapper.lambda().orderByDesc(DictCategory::getCreatedAt).orderByDesc(DictCategory::getId);
    }

    /**
     * 列表显示模型转换
     *
     * @param dictCategoryList 数据字典类别列表
     * @return List<DictCategoryVO>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    public List<DictCategoryVO> convertDictCategoryVoList(List<DictCategory> dictCategoryList) {
        return DictCategoryConvert.INSTANCE.convertDictCategoryVoList(dictCategoryList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param dictCategoryVoList 数据字典类别VO列表
     * @return List<DictCategory>
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private List<DictCategoryVO> enhanceListResult(List<DictCategoryVO> dictCategoryVoList) {
        dictCategoryVoList.forEach(dictCategoryVO -> {
        });
        return dictCategoryVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return DictCategoryVO
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public DictCategoryVO getById(Long id) {
        DictCategory dictCategory = dictCategoryRepository.getById(id);
        DictCategoryVO dictCategoryVo = convertDictCategoryVo(dictCategory);
        return enhanceResult(dictCategoryVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param dictCategory 数据字典类别
     * @return DictCategoryVO
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictCategoryVO convertDictCategoryVo(DictCategory dictCategory) {
        return DictCategoryConvert.INSTANCE.convertDictCategoryVo(dictCategory);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param dictCategoryVO 数据字典类别VO
     * @return DictCategory
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictCategoryVO enhanceResult(DictCategoryVO dictCategoryVO) {
        return dictCategoryVO;
    }

    /**
     * 新增数据字典类别
     *
     * @param dictCategorySaveDto 数据字典类别新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(DictCategorySaveDTO dictCategorySaveDto) {
        saveCheck(dictCategorySaveDto);
        DictCategory dictCategory = convertDictCategorySaveModel(dictCategorySaveDto);
        return dictCategoryRepository.save(dictCategory);
    }

    /**
     * 保存检查
     *
     * @param dictCategorySaveDto 数据字典类别保存Dto
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void saveCheck(DictCategorySaveDTO dictCategorySaveDto) {
        OssPurposeDictionaryPolicy.assertCreatable(dictCategorySaveDto.getCode());
        ArgumentAssert.notNull(dictCategorySaveDto.getType(), "字典类别类型不能为空");
        ArgumentAssert.notNull(dictCategorySaveDto.getCode(), "字典类别编码不能为空");
        ArgumentAssert.notNull(dictCategorySaveDto.getName(), "字典类别名称不能为空");
        long count = dictCategoryRepository.count(new LambdaQueryWrapper<DictCategory>().eq(DictCategory::getCode, dictCategorySaveDto.getCode()));
        ArgumentAssert.isFalse(count > 0, "字典类别编码重复");
    }

    /**
     * 新增模型转换
     *
     * @param dictCategorySaveDto 数据字典类别保存Dto
     * @return DictCategory
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private DictCategory convertDictCategorySaveModel(DictCategorySaveDTO dictCategorySaveDto) {
        return DictCategoryConvert.INSTANCE.convertDictCategory(dictCategorySaveDto);
    }

    /**
     * 修改数据字典类别
     *
     * @param dictCategoryUpdateDto 数据字典类别修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(DictCategoryUpdateDTO dictCategoryUpdateDto) {
        updateCheck(dictCategoryUpdateDto);
        DictCategory dictCategory = convertUpdateDictCategoryModel(dictCategoryUpdateDto);
        DictCategory originalDictCategory = dictCategoryRepository.getById(dictCategory.getId());
        ArgumentAssert.notNull(originalDictCategory, "字典类别不存在");
        OssPurposeDictionaryPolicy.assertIdentityUnchanged(originalDictCategory.getCode(), null, null,
                dictCategory.getCode(), null, null);
        if (OssPurposeDictionaryPolicy.isProtected(originalDictCategory.getCode())) {
            ArgumentAssert.isTrue(StringUtils.equals(originalDictCategory.getType(), dictCategory.getType()),
                    "系统内置OSS用途类别类型不可修改");
        }
        boolean updated = dictCategoryRepository.updateById(dictCategory);
        if (updated) {
            // 判断数据类别编码是否一致，如果不一致，更新字典项
            if (!StringUtils.equals(originalDictCategory.getCode(), dictCategory.getCode())) {
                // 查询是否有数据字典，如果存在，更新数据类别编码，使缓存失效
                List<Dict> dictList = dictRepository.listByDataType(originalDictCategory.getCode());
                if (CollectionUtils.isNotEmpty(dictList)) {
                    for (Dict dict : dictList) {
                        dict.setDataType(dictCategory.getCode());
                    }
                    dictRepository.updateBatchById(dictList);
                    CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(dictCategory.getCode());
                    dictRepository.delCache(cacheKey);
                }
            }
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param dictCategoryUpdateDto 数据字典类别更新对象
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void updateCheck(DictCategoryUpdateDTO dictCategoryUpdateDto) {
        ArgumentAssert.notNull(dictCategoryUpdateDto.getId(), "字典类别ID不能为空");
        ArgumentAssert.notNull(dictCategoryUpdateDto.getCode(), "字典类别编码不能为空");
        long count = dictCategoryRepository.count(new LambdaQueryWrapper<DictCategory>().eq(DictCategory::getCode, dictCategoryUpdateDto.getCode())
                .ne(DictCategory::getId, dictCategoryUpdateDto.getId()));
        ArgumentAssert.isFalse(count > 0, "字典类别编码重复");
    }

    /**
     * 构建修改条件
     *
     * @param dictCategory 数据字典类别
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-01-26
     */
    private void buildUpdateWrapper(DictCategory dictCategory, LambdaUpdateWrapper<DictCategory> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(DictCategory::getId, dictCategory.getId());
    }

    /**
     * 修改模型转换
     *
     * @param dictCategoryUpdateDto 数据字典类别更新对象
     * @return DictCategory
     * @author zhouxinlei
     * @since 2024-01-26
     */
    public DictCategory convertUpdateDictCategoryModel(DictCategoryUpdateDTO dictCategoryUpdateDto) {
        ArgumentAssert.notNull(dictCategoryUpdateDto.getId(), "ID不能为空");
        return DictCategoryConvert.INSTANCE.convertDictCategory(dictCategoryUpdateDto);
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
        DictCategory dictCategory = dictCategoryRepository.getById(id);
        if (dictCategory == null) {
            return true;
        }
        OssPurposeDictionaryPolicy.assertDeletable(dictCategory.getCode());
        boolean removed = dictCategoryRepository.removeById(id);
        dictRepository.removeByDataType(dictCategory.getCode());
        return removed;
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
     * @param dictCategoryDto 数据字典类别导出DTO
     * @param response        http response
     * @author zhouxinlei
     * @since 2024-01-26
     */
    @Override
    public void exportData(DictCategoryDTO dictCategoryDto, HttpServletResponse response) {

    }
}
