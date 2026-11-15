package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationReceiptVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetOptionVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetStatusVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssStorageManagementService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台OSS分发目标 前端控制器
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/oss-publication-target")
@Api(tags = {"平台OSS分发目标管理"})
@RequiredArgsConstructor
public class OssPublicationTargetController {

    private final OssStorageManagementService ossStorageManagementService;

    /**
     * 查询受控发布目标及其发布状态。
     *
     * @return 发布目标与各目标的版本状态
     */
    @ApiOperation(
            value = "平台OSS分发目标列表查询",
            httpMethod = "POST",
            response = OssPublicationTargetStatusVO.class)
    @HttpRequestLog(value = "平台OSS分发目标列表查询")
    @PostMapping("/list")
    public List<OssPublicationTargetStatusVO> ossPublicationTargetList() {
        return ossStorageManagementService.targetStatuses();
    }

    /**
     * 读取当前部署允许的服务、环境位置及启用租户。
     *
     * @return 发布目标表单的受控选项
     */
    @ApiOperation(
            value = "平台OSS分发目标选项查询",
            httpMethod = "GET",
            response = OssPublicationTargetOptionVO.class)
    @HttpRequestLog(value = "平台OSS分发目标选项查询")
    @GetMapping("/options")
    public OssPublicationTargetOptionVO ossPublicationTargetOptions() {
        return ossStorageManagementService.targetOptions();
    }

    /**
     * 保存分发目标及挂载范围，并登记受影响目标的发布任务。
     *
     * @param ossPublicationTargetSaveDto 发布目标及挂载范围保存参数
     * @return 受影响目标的发布入队回执
     */
    @ApiOperation(
            value = "平台OSS分发目标保存",
            httpMethod = "POST",
            response = OssPublicationReceiptVO.class)
    @HttpRequestLog(value = "平台OSS分发目标保存")
    @PostMapping("/save")
    public OssPublicationReceiptVO saveOssPublicationTarget(
            @Validated @RequestBody OssPublicationTargetSaveDTO ossPublicationTargetSaveDto) {
        return OssPublicationReceiptVO.from(
                ossStorageManagementService.savePublicationTarget(
                        ossPublicationTargetSaveDto.command()));
    }

    /**
     * 删除已停用且无启用绑定引用的发布目标；远端文档保留并自然失效。
     *
     * @param id      受控发布目标主键
     * @param version 读取目标时获得的原版本号
     */
    @ApiOperation(value = "平台OSS分发目标删除", httpMethod = "DELETE")
    @HttpRequestLog(value = "平台OSS分发目标删除")
    @DeleteMapping("/delete")
    public void deleteOssPublicationTarget(@RequestParam Long id, @RequestParam Long version) {
        ossStorageManagementService.deletePublicationTarget(id, version);
    }

    /**
     * 远端文档缺失时写入目标最新任务快照，完成受控首次初始化。
     *
     * @param targetId 受控发布目标主键
     * @return 初始化写入的目标定位信息
     */
    @ApiOperation(value = "平台OSS分发目标远端初始化", httpMethod = "POST")
    @HttpRequestLog(value = "平台OSS分发目标远端初始化")
    @PostMapping("/bootstrap")
    public OssPublicationTargetStatusVO bootstrapOssPublicationTarget(
            @RequestParam Long targetId) {
        ossStorageManagementService.bootstrapPublicationTarget(targetId);
        return ossStorageManagementService.targetStatuses().stream()
                .filter(status -> targetId.equals(status.getDefinition().getId()))
                .findFirst()
                .orElse(null);
    }
}
