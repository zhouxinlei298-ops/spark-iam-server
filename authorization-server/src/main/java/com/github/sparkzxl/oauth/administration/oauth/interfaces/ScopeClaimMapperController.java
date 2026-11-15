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
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ScopeClaimMapperService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * Scope扩展声明映射器 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/scope-claim-mapper")
@Api(tags = {"Scope扩展声明映射器管理"})
@RequiredArgsConstructor
public class ScopeClaimMapperController {

    private final ScopeClaimMapperService scopeClaimMapperService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 作用域声明Mapper分页查询。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param scopeClaimMapperDto 作用域声明Mapper请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "Scope扩展声明映射器分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "Scope扩展声明映射器分页查询")
    @PostMapping("/page")
    public Page<ScopeClaimMapperVO> scopeClaimMapperPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                         @RequestBody ScopeClaimMapperDTO scopeClaimMapperDto) {
        return scopeClaimMapperService.page(new Page<>(current, size), scopeClaimMapperDto);
    }

    /**
     * 查询作用域声明Mapper列表。
     *
     * @param scopeClaimMapperDto 作用域声明Mapper请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "Scope扩展声明映射器列表查询", httpMethod = "POST", response = ScopeClaimMapperVO.class)
    @HttpRequestLog(value = "Scope扩展声明映射器列表查询")
    @PostMapping("/list")
    public List<ScopeClaimMapperVO> scopeClaimMapperList(@RequestBody ScopeClaimMapperDTO scopeClaimMapperDto) {
        return scopeClaimMapperService.list(scopeClaimMapperDto);
    }

    /**
     * 获取作用域声明Mapper（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "Scope扩展声明映射器详情查询", httpMethod = "GET", response = ScopeClaimMapperVO.class)
    @HttpRequestLog(value = "Scope扩展声明映射器详情查询")
    @GetMapping("/getById")
    public ScopeClaimMapperVO getScopeClaimMapperById(@RequestParam(value = "id") Long id) {
        return scopeClaimMapperService.getById(id);
    }

    /**
     * 保存作用域声明Mapper。
     *
     * @param scopeClaimMapperSaveDto 作用域声明Mapper保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "Scope扩展声明映射器新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "Scope扩展声明映射器新增")
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.CLAIM_MAPPER_WRITE)
    @AdminPermission("platform:admin")
    public Boolean saveScopeClaimMapper(@Validated @RequestBody ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLAIM_MAPPER_WRITE, String.valueOf(scopeClaimMapperSaveDto.getId() != null ? scopeClaimMapperSaveDto.getId() : "new"),
                Collections.singletonMap("id", String.valueOf(scopeClaimMapperSaveDto.getId() != null ? scopeClaimMapperSaveDto.getId() : "new")));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> scopeClaimMapperService.save(scopeClaimMapperSaveDto));
    }

    /**
     * 更新作用域声明Mapper。
     *
     * @param scopeClaimMapperUpdateDto 作用域声明Mapper更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "Scope扩展声明映射器修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "Scope扩展声明映射器修改")
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.CLAIM_MAPPER_WRITE)
    @AdminPermission("platform:admin")
    public Boolean updateScopeClaimMapper(@Validated @RequestBody ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLAIM_MAPPER_WRITE, String.valueOf(scopeClaimMapperUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(scopeClaimMapperUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> scopeClaimMapperService.updateById(scopeClaimMapperUpdateDto));
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "Scope扩展声明映射器删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "Scope扩展声明映射器删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return scopeClaimMapperService.deleteById(id);
    }
}
