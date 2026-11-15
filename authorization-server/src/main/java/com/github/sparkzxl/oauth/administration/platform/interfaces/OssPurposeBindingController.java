package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationReceiptVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssStorageManagementService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台OSS用途绑定 前端控制器
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Slf4j
@ResponseResult
@RestController
@Validated
@RequestMapping("/admin/platform/oss-purpose-binding")
@Api(tags = {"平台OSS用途绑定管理"})
@RequiredArgsConstructor
public class OssPurposeBindingController {

    private final OssStorageManagementService ossStorageManagementService;

    /**
     * 分页查询消费服务的用途与存储配置绑定。
     *
     * @param current 当前页，从1开始
     * @param size    单页条数，最多100条
     * @return 用途绑定分页
     */
    @ApiOperation(
            value = "平台OSS用途绑定列表查询",
            httpMethod = "POST",
            response = OssPurposeBindingVO.class)
    @HttpRequestLog(value = "平台OSS用途绑定列表查询")
    @PostMapping("/page")
    public Page<OssPurposeBindingVO> ossPurposeBindingPage(
            @javax.validation.constraints.Min(1) @RequestParam("current") Integer current,
            @javax.validation.constraints.Min(1) @javax.validation.constraints.Max(100)
            @RequestParam("size") Integer size) {
        return ossStorageManagementService.bindings(new Page<OssPurposeBindingCommand>(current, size));
    }

    /**
     * 保存用途绑定，并登记受影响目标的发布任务。
     *
     * @param ossPurposeBindingSaveDto 用途绑定保存参数
     * @return 受影响目标的发布入队回执
     */
    @ApiOperation(
            value = "平台OSS用途绑定保存",
            httpMethod = "POST",
            response = OssPublicationReceiptVO.class)
    @HttpRequestLog(value = "平台OSS用途绑定保存")
    @PostMapping("/save")
    public OssPublicationReceiptVO saveOssPurposeBinding(@Validated @RequestBody OssPurposeBindingSaveDTO ossPurposeBindingSaveDto) {
        return OssPublicationReceiptVO.from(ossStorageManagementService.bind(ossPurposeBindingSaveDto.command()));
    }

    /**
     * 删除已停用的用途绑定，并登记受影响目标的发布任务收殓快照。
     *
     * @param id      绑定主键
     * @param version 当前记录的乐观锁版本
     * @return 受影响目标的发布入队回执
     */
    @ApiOperation(
            value = "平台OSS用途绑定删除",
            httpMethod = "DELETE",
            response = OssPublicationReceiptVO.class)
    @HttpRequestLog(value = "平台OSS用途绑定删除")
    @DeleteMapping("/delete")
    public OssPublicationReceiptVO deleteOssPurposeBinding(
            @RequestParam("id") Long id, @RequestParam("version") Long version) {
        return OssPublicationReceiptVO.from(ossStorageManagementService.unbind(id, version));
    }
}
