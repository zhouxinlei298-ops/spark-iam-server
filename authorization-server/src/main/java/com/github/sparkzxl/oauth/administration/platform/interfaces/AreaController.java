package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaLevelOptionVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaTree;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.AreaService;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AreaLevelEnum;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 地区表 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/area")
@Api(tags = {"地区表管理"})
@RequiredArgsConstructor
public class AreaController {

    private final AreaService areaService;

    /**
     * 地区分页查询。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param areaDto 地区请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "地区表分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "地区表分页查询")
    @PostMapping("/page")
    public Page<AreaVO> areaPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                 @RequestBody AreaDTO areaDto) {
        return areaService.page(new Page<>(current, size), areaDto);
    }

    /**
     * 查询地区列表。
     *
     * @param areaDto 地区请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "地区表列表查询", httpMethod = "POST", response = AreaVO.class)
    @HttpRequestLog(value = "地区表列表查询")
    @PostMapping("/list")
    public List<AreaVO> areaList(@RequestBody AreaDTO areaDto) {
        return areaService.listForManagement(areaDto);
    }

    /**
     * 获取地区（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "地区表详情查询", httpMethod = "GET", response = AreaVO.class)
    @HttpRequestLog(value = "地区表详情查询")
    @GetMapping("/getById")
    public AreaVO getAreaById(@RequestParam(value = "id") Long id) {
        return areaService.getById(id);
    }

    /**
     * 获取地区（按编码）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "地区表详情查询", httpMethod = "GET", response = AreaVO.class)
    @HttpRequestLog(value = "地区表详情查询")
    @GetMapping("/getByCode")
    public AreaVO getAreaByCode(@RequestParam(value = "id") String id) {
        return areaService.getAreaByCode(id);
    }

    /**
     * 保存地区。
     *
     * @param areaSaveDto 地区保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "地区表新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "地区表新增")
    @PostMapping("/save")
    public Boolean saveArea(@Validated @RequestBody AreaSaveDTO areaSaveDto) {
        return areaService.save(areaSaveDto);
    }

    /**
     * 更新地区。
     *
     * @param areaUpdateDto 地区更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "地区表修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "地区表修改")
    @PostMapping("/update")
    public Boolean updateArea(@Validated @RequestBody AreaUpdateDTO areaUpdateDto) {
        return areaService.updateById(areaUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "地区表删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "地区表删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return areaService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "地区表批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "地区表批量删除")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return areaService.deleteBatchByIds(deleteDto);
    }

    /**
     * 查询地区树列表。
     *
     * @param areaDto 地区请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("地区Tree列表")
    @HttpRequestLog(value = "地区Tree列表")
    @GetMapping("/tree")
    public List<AreaTree> areaTreeList(AreaDTO areaDto) {
        return areaService.areaTreeList(areaDto);
    }

    /**
     * level选项。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "行政区划级别可选项查询", httpMethod = "GET", response = AreaLevelOptionVO.class)
    @HttpRequestLog(value = "行政区划级别可选项查询")
    @GetMapping("/level/options")
    public List<AreaLevelOptionVO> levelOptions() {
        return Arrays.stream(AreaLevelEnum.values())
                .map(level -> new AreaLevelOptionVO(level.name().toLowerCase(Locale.ROOT), level.getDesc(), level.getCode()))
                .collect(Collectors.toList());
    }

    /**
     * 保存激活地区。
     *
     * @param subDistrict subDistrict参数
     * @return 是否成功
     */
    @ApiOperation("实时保存地区数据")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "subDistrict", value = "上级行政地区码，不填则查询所有省份数据"),
    })
    @GetMapping("/saveActiveArea")
    public boolean saveActiveArea(@RequestParam(value = "subDistrict", required = false) Integer subDistrict) {
        return areaService.saveActiveArea(subDistrict);
    }

}
