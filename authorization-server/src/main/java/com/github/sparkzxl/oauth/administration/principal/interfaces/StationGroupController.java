package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.StationGroupService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 岗位组 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/station-group")
@Api(tags = {"岗位组管理"})
@RequiredArgsConstructor
public class StationGroupController {

    private final StationGroupService stationGroupService;

    /**
     * 岗位组分页查询。
     *
     * @param current         当前页
     * @param size            每页数量
     * @param stationGroupDto 岗位组请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "岗位组分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "岗位组分页查询")
    @PostMapping("/page")
    public Page<StationGroupVO> stationGroupPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                 @RequestBody StationGroupDTO stationGroupDto) {
        return stationGroupService.page(new Page<>(current, size), stationGroupDto);
    }

    /**
     * 查询岗位组列表。
     *
     * @param stationGroupDto 岗位组请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "岗位组列表查询", httpMethod = "POST", response = StationGroupVO.class)
    @HttpRequestLog(value = "岗位组列表查询")
    @PostMapping("/list")
    public List<StationGroupVO> stationGroupList(@RequestBody StationGroupDTO stationGroupDto) {
        return stationGroupService.list(stationGroupDto);
    }

    /**
     * 获取岗位组（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "岗位组详情查询", httpMethod = "GET", response = StationGroupVO.class)
    @HttpRequestLog(value = "岗位组详情查询")
    @GetMapping("/getById")
    public StationGroupVO getStationGroupById(@RequestParam(value = "id") Long id) {
        return stationGroupService.getById(id);
    }

    /**
     * 保存岗位组。
     *
     * @param stationGroupSaveDto 岗位组保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "岗位组新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "岗位组新增")
    @PostMapping("/save")
    public Boolean saveStationGroup(@Validated @RequestBody StationGroupSaveDTO stationGroupSaveDto) {
        return stationGroupService.save(stationGroupSaveDto);
    }

    /**
     * 更新岗位组。
     *
     * @param stationGroupUpdateDto 岗位组更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "岗位组修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "岗位组修改")
    @PostMapping("/update")
    public Boolean updateStationGroup(@Validated @RequestBody StationGroupUpdateDTO stationGroupUpdateDto) {
        return stationGroupService.updateById(stationGroupUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "岗位组删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "岗位组删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return stationGroupService.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return stationGroupService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param stationGroupDto 岗位组导出DTO
     * @param response        响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody StationGroupDTO stationGroupDto, HttpServletResponse response) {
        stationGroupService.exportData(stationGroupDto, response);
    }

}
