package com.github.sparkzxl.integration.admin.api.platform.dictionary;

import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;

import java.util.List;

/**
 * 字典管理操作。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface DictionaryAdministrationOperations {

    /**
     * 查询字典条目列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<DictionaryEntryResult> listDictionaries(DictionaryQuery query);

}
