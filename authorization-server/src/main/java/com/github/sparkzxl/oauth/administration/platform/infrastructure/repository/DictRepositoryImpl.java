package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.core.util.MapHelper;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.github.sparkzxl.mybatis.echo.properties.EchoProperties;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Lists;
import java.io.Serializable;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeDictionaryPolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.DictMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.DictCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.platform.domain.model.dict.ApplicationTypeDictionaryPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.DictDataTypeCacheKeyBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 字典项 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Repository
public class DictRepositoryImpl extends SuperCacheServiceImpl<DictMapper, Dict> implements DictRepository, LoadService {

    @Autowired
    private EchoProperties echoProperties;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Dict> listByDataType(String dataType) {
        CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(dataType);
        Function<CacheKey, Set<Object>> loader = k -> {
            List<Long> dictIdList = listObjs(new LambdaQueryWrapper<Dict>()
                    .select(Dict::getId).eq(Dict::getDataType, dataType)
                    .eq(Dict::getStatus, true), Convert::toLong);
            if (CollectionUtils.isNotEmpty(dictIdList)) {
                return new HashSet<>(dictIdList);
            }
            return Collections.emptySet();
        };
        List<Dict> dictList = listByKey(cacheKey, loader);
        return dictList.stream().sorted(Comparator.comparing(Dict::getSort)).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> types) {
        if (types.isEmpty()) {
            return Collections.emptyMap();
        }
        // 1. 根据 字典编码查询可用的字典列表
        List<Dict> finalDictList = Lists.newArrayList();
        for (Serializable type : types) {
            List<Dict> dictList = listByDataType((String) type);
            if (CollectionUtils.isNotEmpty(dictList)) {
                finalDictList.addAll(dictList);
            }
        }
        // 2. 将 list 转换成 Map，Map的key是字典编码，value是字典名称
        ImmutableMap<String, String> typeMap = MapHelper.uniqueIndex(finalDictList,
                (item) -> StrUtil.join(echoProperties.getDictSeparator(), item.getDataType(), item.getDataValue())
                , Dict::getDataName);
        // 3. 将 Map<String, String> 转换成 Map<Serializable, Object>
        Map<Serializable, Object> typeCodeNameMap = new HashMap<>(typeMap.size());
        typeCodeNameMap.putAll(typeMap);
        return typeCodeNameMap;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(Dict dict) {
        OssPurposeDictionaryPolicy.assertCreatable(dict.getDataType());
        ApplicationTypeDictionaryPolicy.assertCreatable(dict.getDataType(), dict.getDataCode(), dict.getDataValue());
        boolean saved = super.save(dict);
        CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(dict.getDataType());
        delCache(cacheKey);
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean batchSave(List<Dict> dictList) {
        if (CollectionUtils.isEmpty(dictList)) {
            return false;
        }
        dictList.forEach(dict -> {
            OssPurposeDictionaryPolicy.assertCreatable(dict.getDataType());
            ApplicationTypeDictionaryPolicy.assertCreatable(dict.getDataType(), dict.getDataCode(),
                    dict.getDataValue());
        });
        boolean saved = super.saveBatch(dictList);
        if (saved) {
            // 批量失效涉及的字典类别缓存
            dictList.stream()
                    .map(Dict::getDataType)
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .forEach(dataType -> delCache(new DictDataTypeCacheKeyBuilder().key(dataType)));
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(Dict dict) {
        Dict originalDict = getById(dict.getId());
        ArgumentAssert.notNull(originalDict, "字典项为空");
        ArgumentAssert.isTrue(StringUtils.equals(originalDict.getDataType(), dict.getDataType()),
                "字典类别不能变更");
        OssPurposeDictionaryPolicy.assertIdentityUnchanged(originalDict.getDataType(), originalDict.getDataCode(),
                originalDict.getDataValue(), dict.getDataType(), dict.getDataCode(), dict.getDataValue());
        ApplicationTypeDictionaryPolicy.assertMirrorIdentityUnchanged(originalDict.getDataType(),
                originalDict.getDataCode(), originalDict.getDataValue(), dict.getDataType(), dict.getDataCode(),
                dict.getDataValue());
        boolean updateBool = super.updateById(dict);
        CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(originalDict.getDataType());
        delCache(cacheKey);
        return updateBool;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteById(Long id) {
        Dict dict = getById(id);
        ArgumentAssert.notNull(dict, "字典项为空");
        OssPurposeDictionaryPolicy.assertDeletable(dict.getDataType());
        ApplicationTypeDictionaryPolicy.assertDeletable(dict.getDataType());
        boolean removed = super.removeById(id);
        CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(dict.getDataType());
        delCache(cacheKey);
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByDataType(String dataType) {
        OssPurposeDictionaryPolicy.assertDeletable(dataType);
        ApplicationTypeDictionaryPolicy.assertDeletable(dataType);
        List<Dict> dictList = listByDataType(dataType);
        if (CollectionUtils.isEmpty(dictList)) {
            return;
        }
        List<Long> dictIdList = dictList.stream().map(Dict::getId).collect(Collectors.toList());
        super.removeByIds(dictIdList);
        CacheKey cacheKey = new DictDataTypeCacheKeyBuilder().key(dataType);
        delCache(cacheKey);
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new DictCacheKeyBuilder();
    }
}
