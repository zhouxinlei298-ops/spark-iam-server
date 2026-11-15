package com.github.sparkzxl.oauth.administration.platform.interfaces;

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
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.ParameterService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 系统参数 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/parameter")
@Api(tags = {"系统参数管理"})
@RequiredArgsConstructor
public class ParameterController {

    private final ParameterService parameterService;

    /**
     * 参数分页查询。
     *
     * @param current      当前页
     * @param size         每页数量
     * @param parameterDto 参数请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "系统参数分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "系统参数分页查询")
    @PostMapping("/page")
    public Page<ParameterVO> parameterPage(@RequestParam(value = "current") Integer current,
                                           @RequestParam(value = "size") Integer size,
                                           @RequestBody ParameterDTO parameterDto) {
        return parameterService.page(new Page<>(current, size), parameterDto);
    }

    /**
     * 查询参数列表。
     *
     * @param parameterDto 参数请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "系统参数列表查询", httpMethod = "POST", response = ParameterVO.class)
    @HttpRequestLog(value = "系统参数列表查询")
    @PostMapping("/list")
    public List<ParameterVO> parameterList(@RequestBody ParameterDTO parameterDto) {
        return parameterService.list(parameterDto);
    }

    /**
     * 获取参数（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "系统参数详情查询", httpMethod = "GET", response = ParameterVO.class)
    @HttpRequestLog(value = "系统参数详情查询")
    @GetMapping("/getById")
    public ParameterVO getParameterById(@RequestParam(value = "id") Long id) {
        return parameterService.getById(id);
    }

    /**
     * 保存参数。
     *
     * @param parameterSaveDto 参数保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "系统参数新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "系统参数新增")
    @PostMapping("/save")
    public Boolean saveParameter(@Validated @RequestBody ParameterSaveDTO parameterSaveDto) {
        return parameterService.save(parameterSaveDto);
    }

    /**
     * 更新参数。
     *
     * @param parameterUpdateDto 参数更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "系统参数修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "系统参数修改")
    @PostMapping("/update")
    public Boolean updateParameter(@Validated @RequestBody ParameterUpdateDTO parameterUpdateDto) {
        return parameterService.updateById(parameterUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "系统参数删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "系统参数删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return parameterService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "系统参数批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "系统参数批量删除")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return parameterService.deleteBatchByIds(deleteDto);
    }

}
