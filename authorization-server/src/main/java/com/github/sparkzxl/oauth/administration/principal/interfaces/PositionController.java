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
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PositionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 职位信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/position")
@Api(tags = {"职位信息管理"})
@RequiredArgsConstructor
public class PositionController {

    private final PositionService positionService;

    /**
     * 位置分页查询。
     *
     * @param current     当前页
     * @param size        每页数量
     * @param positionDto 位置请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "职位信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "职位信息分页查询")
    @PostMapping("/page")
    public Page<PositionVO> positionPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                         @RequestBody PositionDTO positionDto) {
        return positionService.page(new Page<>(current, size), positionDto);
    }

    /**
     * 查询位置列表。
     *
     * @param positionDto 位置请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "职位信息列表查询", httpMethod = "POST", response = PositionVO.class)
    @HttpRequestLog(value = "职位信息列表查询")
    @PostMapping("/list")
    public List<PositionVO> positionList(@RequestBody PositionDTO positionDto) {
        return positionService.list(positionDto);
    }

    /**
     * 获取位置（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "职位信息详情查询", httpMethod = "GET", response = PositionVO.class)
    @HttpRequestLog(value = "职位信息详情查询")
    @GetMapping("/getById")
    public PositionVO getPositionById(@RequestParam(value = "id") Long id) {
        return positionService.getById(id);
    }

    /**
     * 保存位置。
     *
     * @param positionSaveDto 位置保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "职位信息新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "职位信息新增")
    @PostMapping("/save")
    public Boolean savePosition(@Validated @RequestBody PositionSaveDTO positionSaveDto) {
        return positionService.save(positionSaveDto);
    }

    /**
     * 更新位置。
     *
     * @param positionUpdateDto 位置更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "职位信息修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "职位信息修改")
    @PostMapping("/update")
    public Boolean updatePosition(@Validated @RequestBody PositionUpdateDTO positionUpdateDto) {
        return positionService.updateById(positionUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "职位信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "职位信息删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return positionService.deleteById(id);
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
        return positionService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param positionDto 职位信息导出DTO
     * @param response    响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody PositionDTO positionDto, HttpServletResponse response) {
        positionService.exportData(positionDto, response);
    }

}
