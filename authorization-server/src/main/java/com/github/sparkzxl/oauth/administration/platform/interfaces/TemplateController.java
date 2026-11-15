package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TemplateService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 模板配置 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/template")
@Api(tags = {"模板配置管理"})
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    /**
     * 模板配置分页查询
     *
     * @param current     当前页
     * @param size        分页显示数量
     * @param templateDto 模板配置DTO分页查询对象
     * @return Page<Template>
     */
    @ApiOperation(value = "模板配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "模板配置分页查询")
    @PostMapping("/page")
    public Page<TemplateVO> templatePage(@RequestParam(value = "current") Integer current,
                                         @RequestParam(value = "size") Integer size,
                                         @RequestBody TemplateDTO templateDto) {
        return templateService.page(new Page<>(current, size), templateDto);
    }


    /**
     * 模板配置列表查询
     *
     * @param templateDto 模板配置DTO列表查询对象
     * @return List<TemplateVO>
     */
    @ApiOperation(value = "模板配置列表查询", httpMethod = "POST", response = TemplateVO.class)
    @HttpRequestLog(value = "模板配置列表查询")
    @PostMapping("/list")
    public List<TemplateVO> templateList(@RequestBody TemplateDTO templateDto) {
        return templateService.list(templateDto);
    }

    /**
     * 模板配置详情查询
     *
     * @param id id
     * @return TemplateVO
     */
    @ApiOperation(value = "模板配置详情查询", httpMethod = "GET", response = TemplateVO.class)
    @HttpRequestLog(value = "模板配置详情查询")
    @GetMapping("/getById")
    public TemplateVO getTemplateById(@RequestParam(value = "id") Long id) {
        return templateService.getById(id);
    }

    /**
     * 模板配置新增
     *
     * @param templateSaveDto 模板配置新增DTO
     * @return boolean
     */
    @ApiOperation(value = "模板配置新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "模板配置新增")
    @PostMapping("/save")
    public Boolean saveTemplate(@Validated @RequestBody TemplateSaveDTO templateSaveDto) {
        return templateService.save(templateSaveDto);
    }


    /**
     * 模板配置修改
     *
     * @param templateUpdateDto 模板配置修改DTO
     * @return boolean
     */
    @ApiOperation(value = "模板配置修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "模板配置修改")
    @PostMapping("/update")
    public Boolean updateTemplate(@Validated @RequestBody TemplateUpdateDTO templateUpdateDto) {
        return templateService.updateById(templateUpdateDto);
    }


    /**
     * 模板配置删除
     *
     * @param id id
     * @return Boolean
     */
    @ApiOperation(value = "模板配置删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "模板配置删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return templateService.deleteById(id);
    }

}
