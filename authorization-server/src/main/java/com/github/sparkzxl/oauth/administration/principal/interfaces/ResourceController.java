package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.ResourceService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 资源信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/resource")
@Api(tags = {"资源信息管理"})
@RequiredArgsConstructor
public class ResourceController {

    private final ResourceService resourceService;

    /**
     * 资源分页查询。
     *
     * @param current     当前页
     * @param size        每页数量
     * @param resourceDto 资源请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "资源信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "资源信息分页查询")
    @PostMapping("/page")
    public Page<ResourceVO> resourcePage(@RequestParam(value = "current") Integer current,
                                         @RequestParam(value = "size") Integer size,
                                         @RequestBody ResourceDTO resourceDto) {
        return resourceService.page(new Page<>(current, size), resourceDto);
    }

    /**
     * 查询资源列表。
     *
     * @param resourceDto 资源请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "资源信息列表查询", httpMethod = "POST", response = ResourceVO.class)
    @HttpRequestLog(value = "资源信息列表查询")
    @PostMapping("/list")
    public List<ResourceVO> resourceList(@RequestBody ResourceDTO resourceDto) {
        return resourceService.list(resourceDto);
    }

    /**
     * 获取资源（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "资源信息详情查询", httpMethod = "GET", response = ResourceVO.class)
    @HttpRequestLog(value = "资源信息详情查询")
    @GetMapping("/getById")
    public ResourceVO getResourceById(@RequestParam(value = "id") Long id) {
        return resourceService.getById(id);
    }

    /**
     * 保存资源。
     *
     * @param resourceSaveDto 资源保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "资源信息新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "资源信息新增")
    @OptLogRecord(category = "资源信息", template = "新增资源「#{[name]}」")
    @PostMapping("/save")
    public Boolean saveResource(@Validated @RequestBody ResourceSaveDTO resourceSaveDto) {
        return resourceService.save(resourceSaveDto);
    }

    /**
     * 更新资源。
     *
     * @param resourceUpdateDto 资源更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "资源信息修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "资源信息修改")
    @OptLogRecord(bizNo = "#p0.id", category = "资源信息", template = "修改资源「#{[name]}」")
    @PostMapping("/update")
    public Boolean updateResource(@Validated @RequestBody ResourceUpdateDTO resourceUpdateDto) {
        return resourceService.updateById(resourceUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "资源信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "资源信息删除")
    @OptLogRecord(bizNo = "#p0", category = "资源信息", template = "删除资源")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return resourceService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "资源信息批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "资源信息批量删除")
    @OptLogRecord(category = "资源信息", template = "批量删除资源")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return resourceService.deleteBatchByIds(deleteDto);
    }
}
