package com.github.sparkzxl.oauth.administration.oauth.interfaces;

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
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.OauthScopeService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 全局Scope目录 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/oauth-scope")
@Api(tags = {"全局Scope目录管理"})
@RequiredArgsConstructor
public class OauthScopeController {

    private final OauthScopeService oauthScopeService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * OAuth作用域分页查询。
     *
     * @param current       当前页
     * @param size          每页数量
     * @param oauthScopeDto OAuth作用域请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "全局Scope目录分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "全局Scope目录分页查询")
    @PostMapping("/page")
    public Page<OauthScopeVO> oauthScopePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                             @RequestBody OauthScopeDTO oauthScopeDto) {
        return oauthScopeService.page(new Page<>(current, size), oauthScopeDto);
    }

    /**
     * 查询OAuth作用域列表。
     *
     * @param oauthScopeDto OAuth作用域请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "全局Scope目录列表查询", httpMethod = "POST", response = OauthScopeVO.class)
    @HttpRequestLog(value = "全局Scope目录列表查询")
    @PostMapping("/list")
    public List<OauthScopeVO> oauthScopeList(@RequestBody OauthScopeDTO oauthScopeDto) {
        return oauthScopeService.list(oauthScopeDto);
    }

    /**
     * 获取OAuth作用域（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "全局Scope目录详情查询", httpMethod = "GET", response = OauthScopeVO.class)
    @HttpRequestLog(value = "全局Scope目录详情查询")
    @GetMapping("/getById")
    public OauthScopeVO getOauthScopeById(@RequestParam(value = "id") Long id) {
        return oauthScopeService.getById(id);
    }

    /**
     * 保存OAuth作用域。
     *
     * @param oauthScopeSaveDto OAuth作用域保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "全局Scope目录新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "全局Scope目录新增")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.OAUTH_SCOPE_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveOauthScope(@Validated @RequestBody OauthScopeSaveDTO oauthScopeSaveDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.OAUTH_SCOPE_WRITE, String.valueOf(oauthScopeSaveDto.getId() != null ? oauthScopeSaveDto.getId() : "new"),
                Collections.singletonMap("id", String.valueOf(oauthScopeSaveDto.getId() != null ? oauthScopeSaveDto.getId() : "new")));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> oauthScopeService.save(oauthScopeSaveDto));
    }

    /**
     * 更新OAuth作用域。
     *
     * @param oauthScopeUpdateDto OAuth作用域更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "全局Scope目录修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "全局Scope目录修改")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.OAUTH_SCOPE_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateOauthScope(@Validated @RequestBody OauthScopeUpdateDTO oauthScopeUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.OAUTH_SCOPE_WRITE, String.valueOf(oauthScopeUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(oauthScopeUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> oauthScopeService.updateById(oauthScopeUpdateDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "全局Scope目录删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "全局Scope目录删除")
    @DeleteMapping("/delete")
    @AdminPermission("platform:admin")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return oauthScopeService.deleteById(id);
    }
}
