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
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserRoleRelationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 用户角色关联表 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/user-role-relation")
@Api(tags = {"用户角色关联表管理"})
@RequiredArgsConstructor
public class UserRoleRelationController {

    private final UserRoleRelationService userRoleRelationService;

    /**
     * 用户角色关系分页查询。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param userRoleRelationDto 用户角色关系请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "用户角色关联表分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "用户角色关联表分页查询")
    @PostMapping("/page")
    public Page<UserRoleRelationVO> userRoleRelationPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                         @RequestBody UserRoleRelationDTO userRoleRelationDto) {
        return userRoleRelationService.page(new Page<>(current, size), userRoleRelationDto);
    }

    /**
     * 查询用户角色关系列表。
     *
     * @param userRoleRelationDto 用户角色关系请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "用户角色关联表列表查询", httpMethod = "POST", response = UserRoleRelationVO.class)
    @HttpRequestLog(value = "用户角色关联表列表查询")
    @PostMapping("/list")
    public List<UserRoleRelationVO> userRoleRelationList(@RequestBody UserRoleRelationDTO userRoleRelationDto) {
        return userRoleRelationService.list(userRoleRelationDto);
    }

    /**
     * 获取用户角色关系（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "用户角色关联表详情查询", httpMethod = "GET", response = UserRoleRelationVO.class)
    @HttpRequestLog(value = "用户角色关联表详情查询")
    @GetMapping("/getById")
    public UserRoleRelationVO getUserRoleRelationById(@RequestParam(value = "id") Long id) {
        return userRoleRelationService.getById(id);
    }

    /**
     * 保存用户角色关系。
     *
     * @param userRoleRelationSaveDto 用户角色关系保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "用户角色关联表新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "用户角色关联表新增")
    @PostMapping("/save")
    public Boolean saveUserRoleRelation(@Validated @RequestBody UserRoleRelationSaveDTO userRoleRelationSaveDto) {
        return userRoleRelationService.save(userRoleRelationSaveDto);
    }

    /**
     * 更新用户角色关系。
     *
     * @param userRoleRelationUpdateDto 用户角色关系更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "用户角色关联表修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "用户角色关联表修改")
    @PostMapping("/update")
    public Boolean updateUserRoleRelation(@Validated @RequestBody UserRoleRelationUpdateDTO userRoleRelationUpdateDto) {
        return userRoleRelationService.updateById(userRoleRelationUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "用户角色关联表删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "用户角色关联表删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return userRoleRelationService.deleteById(id);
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
        return userRoleRelationService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param userRoleRelationDto 用户角色关联表导出DTO
     * @param response            响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody UserRoleRelationDTO userRoleRelationDto, HttpServletResponse response) {
        userRoleRelationService.exportData(userRoleRelationDto, response);
    }

}
