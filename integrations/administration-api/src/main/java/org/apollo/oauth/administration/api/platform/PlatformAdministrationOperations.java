package org.apollo.oauth.administration.api.platform;

import java.util.List;

/**
 * 平台管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface PlatformAdministrationOperations {

    /**
     * 查询Dictionaries列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<DictionaryEntryResult> listDictionaries(DictionaryQuery query);

    /**
     * 查询地区列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<AreaResult> listAreas(AreaQuery query);

    /**
     * 地区树。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<AreaTreeResult> areaTree(AreaQuery query);
}
