package com.github.sparkzxl.oauth.administration.principal.interfaces;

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
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserGroupService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 用户组 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/user-group")
@Api(tags = {"用户组管理"})
@RequiredArgsConstructor
public class UserGroupController {

    private final UserGroupService userGroupService;

    /**
     * 用户组分页查询
     *
     * @param current      当前页
     * @param size         分页显示数量
     * @param userGroupDto 用户组DTO分页查询对象
     * @return Page<UserGroup>
     */
    @ApiOperation(value = "用户组分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "用户组分页查询")
    @PostMapping("/page")
    public Page<UserGroupVO> userGroupPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                           @RequestBody UserGroupDTO userGroupDto) {
        return userGroupService.page(new Page<>(current, size), userGroupDto);
    }


    /**
     * 用户组列表查询
     *
     * @param userGroupDto 用户组DTO列表查询对象
     * @return List<UserGroupVO>
     */
    @ApiOperation(value = "用户组列表查询", httpMethod = "POST", response = UserGroupVO.class)
    @HttpRequestLog(value = "用户组列表查询")
    @PostMapping("/list")
    public List<UserGroupVO> userGroupList(@RequestBody UserGroupDTO userGroupDto) {
        return userGroupService.list(userGroupDto);
    }

    /**
     * 用户组详情查询
     *
     * @param id id
     * @return UserGroupVO
     */
    @ApiOperation(value = "用户组详情查询", httpMethod = "GET", response = UserGroupVO.class)
    @HttpRequestLog(value = "用户组详情查询")
    @GetMapping("/getById")
    public UserGroupVO getUserGroupById(@RequestParam(value = "id") Long id) {
        return userGroupService.getById(id);
    }

    /**
     * 用户组新增
     *
     * @param userGroupSaveDto 用户组新增DTO
     * @return boolean
     */
    @ApiOperation(value = "用户组新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "用户组新增")
    @PostMapping("/save")
    public Boolean saveUserGroup(@Validated @RequestBody UserGroupSaveDTO userGroupSaveDto) {
        return userGroupService.save(userGroupSaveDto);
    }


    /**
     * 用户组修改
     *
     * @param userGroupUpdateDto 用户组修改DTO
     * @return boolean
     */
    @ApiOperation(value = "用户组修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "用户组修改")
    @PostMapping("/update")
    public Boolean updateUserGroup(@Validated @RequestBody UserGroupUpdateDTO userGroupUpdateDto) {
        return userGroupService.updateById(userGroupUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "用户组删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "用户组删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return userGroupService.deleteById(id);
    }

}
