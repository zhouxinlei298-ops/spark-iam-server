package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictBatchSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictTypeDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 字典项 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/dict")
@Api(tags = {"字典项管理"})
@RequiredArgsConstructor
public class DictController {

    private final DictService dictService;

    /**
     * 字典分页查询。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param dictDto 字典请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "字典项分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "字典项分页查询")
    @PostMapping("/page")
    public Page<DictVO> dictPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                 @RequestBody DictDTO dictDto) {
        return dictService.page(new Page<>(current, size), dictDto);
    }

    /**
     * 查询字典列表。
     *
     * @param dictDto 字典请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "字典项列表查询", httpMethod = "POST", response = DictVO.class)
    @HttpRequestLog(value = "字典项列表查询")
    @PostMapping("/list")
    public List<DictVO> dictList(@RequestBody DictDTO dictDto) {
        return dictService.list(dictDto);
    }

    /**
     * 查询数据类型列表。
     *
     * @param dataType 数据类型参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "字典项列表查询", httpMethod = "GET", response = DictVO.class)
    @HttpRequestLog(value = "字典项列表查询")
    @GetMapping("/listByDataType")
    public List<DictVO> listByDataType(@RequestParam(value = "dataType") String dataType) {
        return dictService.listByDataType(dataType);
    }

    /**
     * 查询数据类型列表。
     *
     * @param dictTypeDto 字典类型请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "按字典类型分组查询字典项", httpMethod = "POST", response = Map.class)
    @HttpRequestLog(value = "按字典类型分组查询字典项")
    @PostMapping("/listByDataTypes")
    public Map<String, List<DictVO>> listByDataTypes(@Validated @RequestBody DictTypeDTO dictTypeDto) {
        return dictService.listByDataTypes(dictTypeDto.getDataTypes());
    }

    /**
     * 获取字典（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "字典项详情查询", httpMethod = "GET", response = DictVO.class)
    @HttpRequestLog(value = "字典项详情查询")
    @GetMapping("/getById")
    public DictVO getDictById(@RequestParam(value = "id") Long id) {
        return dictService.getById(id);
    }

    /**
     * 保存字典。
     *
     * @param dictSaveDto 字典保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "字典项新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "字典项新增")
    @PostMapping("/save")
    public Boolean saveDict(@Validated @RequestBody DictSaveDTO dictSaveDto) {
        return dictService.save(dictSaveDto);
    }

    /**
     * 批量Save字典。
     *
     * @param batchSaveDto 批量保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "字典项批量新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "字典项批量新增")
    @PostMapping("/batch-save")
    public Boolean batchSaveDict(@Validated @RequestBody DictBatchSaveDTO batchSaveDto) {
        return dictService.batchSave(batchSaveDto);
    }

    /**
     * 更新字典。
     *
     * @param dictUpdateDto 字典更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "字典项修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "字典项修改")
    @PostMapping("/update")
    public Boolean updateDict(@Validated @RequestBody DictUpdateDTO dictUpdateDto) {
        return dictService.updateById(dictUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "字典项删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "字典项删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return dictService.deleteById(id);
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
        return dictService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param dictDto  字典项导出DTO
     * @param response 响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody DictDTO dictDto, HttpServletResponse response) {
        dictService.exportData(dictDto, response);
    }

}
