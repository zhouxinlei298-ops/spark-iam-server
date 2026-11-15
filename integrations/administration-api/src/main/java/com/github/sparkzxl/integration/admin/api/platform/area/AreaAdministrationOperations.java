package com.github.sparkzxl.integration.admin.api.platform.area;

import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;

import java.util.List;

/**
 * 区域管理操作。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface AreaAdministrationOperations {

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
