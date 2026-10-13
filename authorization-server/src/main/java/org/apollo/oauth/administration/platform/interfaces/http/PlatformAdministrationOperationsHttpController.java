package org.apollo.oauth.administration.platform.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter exposing the {@link PlatformAdministrationOperations} contract under
 * /**
 * 平台管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class PlatformAdministrationOperationsHttpController {

    private final PlatformAdministrationOperations operations;

    /**
     * 查询Dictionaries列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/dictionaries:list")
    public List<DictionaryEntryResult> listDictionaries(@RequestBody DictionaryQuery query) {
        return operations.listDictionaries(query);
    }

    /**
     * 查询地区列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/areas:list")
    public List<AreaResult> listAreas(@RequestBody AreaQuery query) {
        return operations.listAreas(query);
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
        return operations.areaTree(query);
    }
}
