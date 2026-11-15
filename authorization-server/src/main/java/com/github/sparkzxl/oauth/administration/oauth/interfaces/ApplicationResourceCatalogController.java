package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceStatusDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceBindingSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationProtocolProfileVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationIntrospectionScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationResourceCatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 资源目录与应用协议 profile 只读控制器。
 * </p>
 *
 * <p>前端据此渲染"该应用可用的 resource"，不得在本地维护 resource 常量；本控制器不提供写入语义，
 * 目录与绑定的变更属于独立的管理面议题。接口走宿主既有的 {@code /admin/**} 安全边界。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/resource-catalog")
@Api(tags = {"资源目录与应用协议 profile 只读查询"})
@RequiredArgsConstructor
public class ApplicationResourceCatalogController {

    private final ApplicationResourceCatalogService applicationResourceCatalogService;

    /**
     * 查询应用的协议 profile 与当前有效资源绑定。
     *
     * @param appId 应用标识
     * @return 展示对象；应用未登记、profile 停用或配置非法时 {@code data} 为 null（fail-closed）
     */
    @ApiOperation(value = "查询应用协议 profile 与有效资源绑定", httpMethod = "GET",
            response = ApplicationProtocolProfileVO.class)
    @HttpRequestLog(value = "查询应用协议 profile 与有效资源绑定")
    @GetMapping("/profile/{appId}")
    public ApplicationProtocolProfileVO protocolProfile(@PathVariable("appId") String appId) {
        return applicationResourceCatalogService.protocolProfile(appId);
    }

    /** CAS 保存应用内省范围登记，沿用管理操作审计链。 */
    @ApiOperation(value = "保存应用内省范围登记", httpMethod = "POST", response = String.class)
    @HttpRequestLog(value = "保存应用内省范围登记")
    @OptLogRecord(category = "应用协议档案", template = "变更应用「#{[appId]}」内省范围登记")
    @PostMapping("/profile/introspection-scope")
    public String saveIntrospectionScope(@RequestBody ApplicationIntrospectionScopeSaveDTO dto) {
        return applicationResourceCatalogService.saveIntrospectionScope(dto);
    }

    /**
     * 分页查询资源目录。
     *
     * @param current       当前页
     * @param size          每页数量
     * @param resourceScope 资源范围过滤（TENANT / PLATFORM）；为空不限制
     * @param enabled       启用状态过滤；为空不限制
     * @param keyword       资源 URI 关键字；为空不限制
     * @return 分页结果
     */
    @ApiOperation(value = "资源目录分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "资源目录分页查询")
    @PostMapping("/page")
    public Page<ApiResourceVO> resourcePage(
            @RequestParam(value = "current") Integer current,
            @RequestParam(value = "size") Integer size,
            @RequestParam(value = "resourceScope", required = false) String resourceScope,
            @RequestParam(value = "enabled", required = false) Boolean enabled,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return applicationResourceCatalogService.resourcePage(
                new Page<>(current, size), resourceScope, enabled, keyword);
    }

    /**
     * 列出全部启用资源（用于下拉选择）。
     *
     * @param resourceScope 资源范围过滤；为空不限制
     * @return 资源列表
     */
    @ApiOperation(value = "资源目录列表查询", httpMethod = "POST", response = ApiResourceVO.class)
    @HttpRequestLog(value = "资源目录列表查询")
    @PostMapping("/list")
    public List<ApiResourceVO> resourceList(
            @RequestParam(value = "resourceScope", required = false) String resourceScope) {
        return applicationResourceCatalogService.resourceList(resourceScope);
    }

    /**
     * 登记或更新资源目录行。
     *
     * @param dto 资源登记参数
     * @return 规范化后的资源 URI
     */
    @ApiOperation(value = "登记或更新资源目录行", httpMethod = "POST", response = String.class)
    @HttpRequestLog(value = "登记或更新资源目录行")
    @OptLogRecord(category = "资源目录",
            template = "登记或更新资源「#{[resourceIndicator]}」（范围：#{[resourceScope]}）")
    @PostMapping("/resource/save")
    public String saveResource(@RequestBody ApiResourceSaveDTO dto) {
        return applicationResourceCatalogService.saveResource(dto);
    }

    /**
     * 启用或停用资源目录行。
     *
     * @param dto 资源 URI、目标状态与期望版本
     * @return 规范化后的资源 URI
     */
    @ApiOperation(value = "启用或停用资源目录行", httpMethod = "POST", response = String.class)
    @HttpRequestLog(value = "启用或停用资源目录行")
    @OptLogRecord(category = "资源目录", template = "变更资源状态「#{[resourceIndicator]}」")
    @PostMapping("/resource/status")
    public String updateResourceStatus(@RequestBody ApiResourceStatusDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("resource status request is required");
        }
        return applicationResourceCatalogService.updateResourceStatus(dto.getResourceIndicator(),
                dto.getEnabled(), dto.getExpectedVersion());
    }

    /**
     * 登记或更新应用资源绑定。
     *
     * @param dto 绑定登记参数
     * @return 规范化后的资源 URI
     */
    @ApiOperation(value = "登记或更新应用资源绑定", httpMethod = "POST", response = String.class)
    @HttpRequestLog(value = "登记或更新应用资源绑定")
    @OptLogRecord(category = "资源绑定",
            template = "为应用「#{[appId]}」登记资源「#{[resourceIndicator]}」")
    @PostMapping("/binding/save")
    public String saveBinding(@RequestBody ApplicationResourceBindingSaveDTO dto) {
        return applicationResourceCatalogService.saveBinding(dto);
    }

    /**
     * 删除应用资源绑定。
     *
     * @param dto 应用标识与资源 URI
     * @return 规范化后的资源 URI
     */
    @ApiOperation(value = "删除应用资源绑定", httpMethod = "POST", response = String.class)
    @HttpRequestLog(value = "删除应用资源绑定")
    @OptLogRecord(category = "资源绑定", template = "删除应用「#{[appId]}」的资源绑定")
    @PostMapping("/binding/remove")
    public String removeBinding(@RequestBody ApplicationResourceBindingSaveDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("resource binding request is required");
        }
        return applicationResourceCatalogService.removeBinding(dto.getAppId(), dto.getResourceIndicator());
    }
}
