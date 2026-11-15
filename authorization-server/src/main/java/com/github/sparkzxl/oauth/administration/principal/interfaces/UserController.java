package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserConsentQueryService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 用户信息 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 * @see UserService
 * @see UserDTO
 * @see UserPageVO
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/user")
@Api(tags = {"用户信息管理"})
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserConsentQueryService userConsentQueryService;
    private final CurrentTenantProvider currentTenantProvider;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 管理端用户分页查询；返回组织数量，不返回RBAC权限快照。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param userDto 用户请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "管理端用户信息分页查询", httpMethod = "POST", response = UserPageVO.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "管理端用户信息分页查询")
    @PostMapping("/page/management")
    public Page<UserPageVO> pageByManagement(@RequestParam(value = "current") Integer current,
                                             @RequestParam(value = "size") Integer size,
                                             @RequestBody UserDTO userDto) {
        return userService.pageByManagement(new Page<>(current, size), userDto);
    }

    /**
     * RBAC用户分页查询；RBAC结构化条件可选，rbacDataEnabled独立控制权限快照注入。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param userDto RBAC用户请求参数
     * @return 用户分页结果
     */
    @ApiOperation(value = "RBAC用户信息分页查询", httpMethod = "POST", response = UserPageVO.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "RBAC用户信息分页查询")
    @PostMapping("/page/rbac")
    public Page<UserPageVO> pageByRbac(@RequestParam(value = "current") Integer current,
                                       @RequestParam(value = "size") Integer size,
                                       @RequestBody UserDTO userDto) {
        return userService.pageByRbac(new Page<>(current, size), userDto);
    }

    /**
     * 兼容旧前端的用户分页入口；语义等同于管理端分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param userDto 用户请求参数
     * @return 分页结果
     */
    @Deprecated
    @ApiOperation(value = "用户信息分页查询（兼容旧接口）", httpMethod = "POST", response = UserPageVO.class)
    @HttpRequestLog(value = "用户信息分页查询")
    @PostMapping("/page")
    public Page<UserPageVO> userPage(@RequestParam(value = "current") Integer current,
                                     @RequestParam(value = "size") Integer size,
                                     @RequestBody UserDTO userDto) {
        return userService.pageByManagement(new Page<>(current, size), userDto);
    }

    /**
     * 查询用户列表。
     *
     * @param userDto 用户请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "用户信息列表查询", httpMethod = "POST", response = UserVO.class)
    @HttpRequestLog(value = "用户信息列表查询")
    @PostMapping("/list")
    public List<UserVO> userList(@RequestBody UserDTO userDto) {
        return userService.listForManagement(userDto);
    }

    /**
     * 获取用户（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "用户信息详情查询", httpMethod = "GET", response = UserVO.class)
    @HttpRequestLog(value = "用户信息详情查询")
    @GetMapping("/getById")
    public UserVO getUserById(@RequestParam(value = "id") Long id) {
        return userService.getById(id);
    }

    /**
     * 用户同意。
     *
     * @param userId 用户ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询用户协议同意记录", httpMethod = "GET", response = UserConsentVO.class)
    @HttpRequestLog(value = "查询用户协议同意记录")
    @GetMapping("/consents")
    public List<UserConsentVO> userConsents(@RequestParam(value = "userId") Long userId) {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        return userConsentQueryService.listByTenantAndUser(tenantId, userId);
    }

    /**
     * 保存用户。
     *
     * @param userSaveDto 用户保存请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "用户信息新增", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "用户信息新增", request = false)
    @OptLogRecord(category = "用户信息", template = "新增用户「#{[name]}」（账号：#{[username]}）")
    @PostMapping("/save")
    public Long saveUser(@Validated @RequestBody UserSaveDTO userSaveDto) {
        return userService.save(userSaveDto);
    }

    /**
     * 更新用户。
     *
     * @param userUpdateDto 用户更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "用户信息修改", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "用户信息修改")
    @OptLogRecord(bizNo = "#p0.id", category = "用户信息", template = "修改用户「#{[name]}」（账号：#{[username]}）")
    @PostMapping("/update")
    public Long updateUser(@Validated @RequestBody UserUpdateDTO userUpdateDto) {
        return userService.updateById(userUpdateDto);
    }

    /**
     * 更新用户Basic信息。
     *
     * @param basicInfoUpdateDto basic信息更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "用户基本信息修改", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "用户基本信息修改")
    @OptLogRecord(bizNo = "#p0.id", category = "用户信息", template = "修改用户基本信息「#{[name]}」")
    @PostMapping("/basic-info/update")
    public Long updateUserBasicInfo(@Validated @RequestBody UserBasicInfoUpdateDTO basicInfoUpdateDto) {
        return userService.updateUserBasicInfo(basicInfoUpdateDto);
    }

    /**
     * forgot密码。
     *
     * @param forgotPasswordDto forgot密码请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "忘记密码修改", httpMethod = "POST", response = boolean.class)
    @HttpRequestLog(value = "用户密码修改", request = false)
    @OptLogRecord(category = "用户信息", template = "修改用户密码")
    @PostMapping("/forgotPassword")
    public boolean forgotPassword(@Validated @RequestBody ForgotPasswordDTO forgotPasswordDto) {
        return userService.forgotPassword(forgotPasswordDto);
    }

    /**
     * 重置密码。
     *
     * @param resetUserPasswordDto 重置用户密码请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "重置用户密码", httpMethod = "POST", response = boolean.class)
    @HttpRequestLog(value = "重置用户密码", request = false)
    @OptLogRecord(bizNo = "#p0.id", category = "用户信息", template = "重置用户密码")
    @PostMapping("/resetPassword")
    @SensitiveOperationGuarded("USER_PASSWORD_RESET")
    @AdminPermission("platform:admin")
    public boolean resetPassword(@Validated @RequestBody UserResetPasswordDTO resetUserPasswordDto) {
        // 密码值是执行载荷不进 hash；存在性校验在证据消费前完成。
        ArgumentAssert.notNull(userService.getById(resetUserPasswordDto.getId()), "用户不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.USER_PASSWORD_RESET,
                String.valueOf(resetUserPasswordDto.getId()),
                java.util.Collections.singletonMap("id", String.valueOf(resetUserPasswordDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> userService.resetPassword(resetUserPasswordDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "用户信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "用户信息删除")
    @OptLogRecord(bizNo = "#p0", category = "用户信息", template = "删除用户")
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded("USER_DELETE")
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        // 廉价校验前置：存在性在证据消费前确认（B10/T3）。
        ArgumentAssert.notNull(userService.getById(id), "用户不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.USER_DELETE, String.valueOf(id),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> userService.deleteById(id));
    }

    /**
     * 删除物理（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "用户信息物理删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "用户信息物理删除")
    @OptLogRecord(bizNo = "#p0", category = "用户信息", template = "物理删除用户")
    @DeleteMapping("/deletePhysical")
    @SensitiveOperationGuarded("USER_PHYSICAL_DELETE")
    @AdminPermission("platform:admin")
    public Boolean deletePhysicalById(@RequestParam(value = "id") Long id) {
        ArgumentAssert.notNull(userService.getById(id), "用户不存在");
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.USER_PHYSICAL_DELETE, String.valueOf(id),
                java.util.Collections.singletonMap("id", String.valueOf(id)));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> userService.deletePhysicalById(id));
    }

}
