package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealAuditQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 保护字段揭示审计控制器。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@ResponseResult
@RestController
@RequestMapping("/admin/protection/reveal-audit")
@Api(tags = {"受保护字段揭示审计"})
@RequiredArgsConstructor
public class ProtectedFieldRevealAuditController {

    private final ProtectedFieldRevealAuditQueryService queryService;

    /**
     * 分页。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @ApiOperation(value = "受保护字段揭示审计分页查询", httpMethod = "POST",
            response = ProtectedFieldRevealAuditResult.class)
    @HttpRequestLog(value = "受保护字段揭示审计分页查询")
    @PostMapping("/page")
    public PageResult<ProtectedFieldRevealAuditResult> page(@RequestBody ProtectedFieldRevealAuditQuery query) {
        return ProtectedFieldRevealContractMapper.toContract(queryService.page(ProtectedFieldRevealContractMapper.toApplication(query)));
    }
}
