package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.StationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 岗位信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/station")
@Api(tags = {"岗位信息管理"})
@RequiredArgsConstructor
public class StationController {

    private final StationService stationService;

    /**
     * 岗位分页查询。
     *
     * @param current    当前页
     * @param size       每页数量
     * @param stationDto 岗位请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "岗位信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "岗位信息分页查询")
    @PostMapping("/page")
    public Page<StationVO> stationPage(@RequestParam(value = "current") Integer current,
                                       @RequestParam(value = "size") Integer size,
                                       @RequestBody StationDTO stationDto) {
        return stationService.page(new Page<>(current, size), stationDto);
    }

    /**
     * 查询岗位列表。
     *
     * @param stationDto 岗位请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "岗位信息列表查询", httpMethod = "POST", response = StationVO.class)
    @HttpRequestLog(value = "岗位信息列表查询")
    @PostMapping("/list")
    public List<StationVO> stationList(@RequestBody StationDTO stationDto) {
        return stationService.listForManagement(stationDto);
    }

    /**
     * 获取岗位（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "岗位信息详情查询", httpMethod = "GET", response = StationVO.class)
    @HttpRequestLog(value = "岗位信息详情查询")
    @GetMapping("/getById")
    public StationVO getStationById(@RequestParam(value = "id") Long id) {
        return stationService.getById(id);
    }

    /**
     * 保存岗位。
     *
     * @param stationSaveDto 岗位保存请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "岗位信息新增", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "岗位信息新增")
    @PostMapping("/save")
    public Long saveStation(@Validated @RequestBody StationSaveDTO stationSaveDto) {
        return stationService.save(stationSaveDto);
    }

    /**
     * 更新岗位。
     *
     * @param stationUpdateDto 岗位更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "岗位信息修改", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "岗位信息修改")
    @PostMapping("/update")
    public Long updateStation(@Validated @RequestBody StationUpdateDTO stationUpdateDto) {
        return stationService.updateById(stationUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "岗位信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "岗位信息删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return stationService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "岗位信息批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "岗位信息批量删除")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return stationService.deleteBatchByIds(deleteDto);
    }

}
