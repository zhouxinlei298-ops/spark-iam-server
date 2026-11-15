package com.github.sparkzxl.oauth.administration.platform.interfaces;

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
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategorySaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictCategoryService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 数据字典类别 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/dict_category")
@Api(tags = {"数据字典类别管理"})
@RequiredArgsConstructor
public class DictCategoryController {

    private final DictCategoryService dictCategoryService;

    /**
     * 字典分类分页查询。
     *
     * @param current         当前页
     * @param size            每页数量
     * @param dictCategoryDto 字典分类请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "数据字典类别分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "数据字典类别分页查询")
    @PostMapping("/page")
    public Page<DictCategoryVO> dictCategoryPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                 @RequestBody DictCategoryDTO dictCategoryDto) {
        return dictCategoryService.page(new Page<>(current, size), dictCategoryDto);
    }

    /**
     * 查询字典分类列表。
     *
     * @param dictCategoryDto 字典分类请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "数据字典类别列表查询", httpMethod = "POST", response = DictCategoryVO.class)
    @HttpRequestLog(value = "数据字典类别列表查询")
    @PostMapping("/list")
    public List<DictCategoryVO> dictCategoryList(@RequestBody DictCategoryDTO dictCategoryDto) {
        return dictCategoryService.list(dictCategoryDto);
    }

    /**
     * 获取字典分类（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "数据字典类别详情查询", httpMethod = "GET", response = DictCategoryVO.class)
    @HttpRequestLog(value = "数据字典类别详情查询")
    @GetMapping("/getById")
    public DictCategoryVO getDictCategoryById(@RequestParam(value = "id") Long id) {
        return dictCategoryService.getById(id);
    }

    /**
     * 保存字典分类。
     *
     * @param dictCategorySaveDto 字典分类保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "数据字典类别新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "数据字典类别新增")
    @PostMapping("/save")
    public Boolean saveDictCategory(@Validated @RequestBody DictCategorySaveDTO dictCategorySaveDto) {
        return dictCategoryService.save(dictCategorySaveDto);
    }

    /**
     * 更新字典分类。
     *
     * @param dictCategoryUpdateDto 字典分类更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "数据字典类别修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "数据字典类别修改")
    @PostMapping("/update")
    public Boolean updateDictCategory(@Validated @RequestBody DictCategoryUpdateDTO dictCategoryUpdateDto) {
        return dictCategoryService.updateById(dictCategoryUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "数据字典类别删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "数据字典类别删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return dictCategoryService.deleteById(id);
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
        return dictCategoryService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param dictCategoryDto 数据字典类别导出DTO
     * @param response        响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody DictCategoryDTO dictCategoryDto, HttpServletResponse response) {
        dictCategoryService.exportData(dictCategoryDto, response);
    }

}
