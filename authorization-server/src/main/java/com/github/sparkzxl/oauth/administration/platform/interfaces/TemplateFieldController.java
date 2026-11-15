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
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.TemplateFieldService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 模板配置字段 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/template_field")
@Api(tags = {"模板配置字段管理"})
@RequiredArgsConstructor
public class TemplateFieldController {

    private final TemplateFieldService templateFieldService;

    /**
     * 模板配置字段分页查询
     *
     * @param current          当前页
     * @param size             分页显示数量
     * @param templateFieldDto 模板配置字段DTO分页查询对象
     * @return Page<TemplateField>
     */
    @ApiOperation(value = "模板配置字段分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "模板配置字段分页查询")
    @PostMapping("/page")
    public Page<TemplateFieldVO> templateFieldPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                   @RequestBody TemplateFieldDTO templateFieldDto) {
        return templateFieldService.page(new Page<>(current, size), templateFieldDto);
    }


    /**
     * 模板配置字段列表查询
     *
     * @param templateFieldDto 模板配置字段DTO列表查询对象
     * @return List<TemplateFieldVO>
     */
    @ApiOperation(value = "模板配置字段列表查询", httpMethod = "POST", response = TemplateFieldVO.class)
    @HttpRequestLog(value = "模板配置字段列表查询")
    @PostMapping("/list")
    public List<TemplateFieldVO> templateFieldList(@RequestBody TemplateFieldDTO templateFieldDto) {
        return templateFieldService.list(templateFieldDto);
    }

    /**
     * 模板配置字段详情查询
     *
     * @param id id
     * @return TemplateFieldVO
     */
    @ApiOperation(value = "模板配置字段详情查询", httpMethod = "GET", response = TemplateFieldVO.class)
    @HttpRequestLog(value = "模板配置字段详情查询")
    @GetMapping("/getById")
    public TemplateFieldVO getTemplateFieldById(@RequestParam(value = "id") Long id) {
        return templateFieldService.getById(id);
    }

    /**
     * 模板配置字段新增
     *
     * @param templateFieldSaveDto 模板配置字段新增DTO
     * @return boolean
     */
    @ApiOperation(value = "模板配置字段新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "模板配置字段新增")
    @PostMapping("/save")
    public Boolean saveTemplateField(@Validated @RequestBody TemplateFieldSaveDTO templateFieldSaveDto) {
        return templateFieldService.save(templateFieldSaveDto);
    }


    /**
     * 模板配置字段修改
     *
     * @param templateFieldUpdateDto 模板配置字段修改DTO
     * @return boolean
     */
    @ApiOperation(value = "模板配置字段修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "模板配置字段修改")
    @PostMapping("/update")
    public Boolean updateTemplateField(@Validated @RequestBody TemplateFieldUpdateDTO templateFieldUpdateDto) {
        return templateFieldService.updateById(templateFieldUpdateDto);
    }


    /**
     * 模板配置字段删除
     *
     * @param id id
     * @return Boolean
     */
    @ApiOperation(value = "模板配置字段删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "模板配置字段删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return templateFieldService.deleteById(id);
    }

}
