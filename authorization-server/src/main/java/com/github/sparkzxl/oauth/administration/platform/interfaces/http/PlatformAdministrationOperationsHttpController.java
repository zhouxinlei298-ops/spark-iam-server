package com.github.sparkzxl.oauth.administration.platform.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class PlatformAdministrationOperationsHttpController {

    private final AreaAdministrationOperations areaOperations;
    private final DictionaryAdministrationOperations dictionaryOperations;

    /**
     * 查询字典条目列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/dictionaries:list")
    public List<DictionaryEntryResult> listDictionaries(@RequestBody DictionaryQuery query) {
        return dictionaryOperations.listDictionaries(query);
    }

    /**
     * 查询地区列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/areas:list")
    public List<AreaResult> listAreas(@RequestBody AreaQuery query) {
        return areaOperations.listAreas(query);
    }

    /**
     * 地区树。
     *
     * @param level    level参数
     * @param status   状态
     * @param parentId 父级ID
     * @return 结果列表，无匹配记录时为空
     */
    @GetMapping("/areas:tree")
    public List<AreaTreeResult> areaTree(@RequestParam(value = "level", required = false) Integer level,
                                         @RequestParam(value = "status", required = false) Boolean status,
                                         @RequestParam(value = "parentId", required = false) String parentId) {
        AreaQuery query = AreaQuery.builder().level(level).status(status).parentId(parentId).build();
        return areaOperations.areaTree(query);
    }
}
