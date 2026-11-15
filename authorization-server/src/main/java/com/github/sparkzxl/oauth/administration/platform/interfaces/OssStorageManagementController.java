package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckStatus;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationReceiptVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationStatus;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssBucketManagementService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import java.util.Collections;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssStorageManagementService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台OSS存储配置 前端控制器
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/oss-storage-config")
@Api(tags = {"平台OSS存储配置管理"})
@RequiredArgsConstructor
public class OssStorageManagementController {

    private final OssStorageManagementService ossStorageManagementService;

    private final OssBucketManagementService ossBucketManagementService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 分页查询存储配置，不返回凭据或密文引用。
     *
     * @param current             当前页码，从1开始
     * @param size                每页记录数量
     * @param ossStorageConfigDto 存储配置查询条件
     * @return 存储配置分页结果
     */
    @ApiOperation(value = "平台OSS存储配置分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10")
    })
    @PostMapping("/page")
    public Page<OssStorageConfigVO> ossStorageConfigPage(
            @RequestParam("current") Integer current,
            @RequestParam("size") Integer size,
            @RequestBody OssStorageConfigDTO ossStorageConfigDto) {
        return ossStorageManagementService.page(new Page<>(current, size), ossStorageConfigDto);
    }

    /**
     * 按管理查询条件读取存储配置列表。
     *
     * @param ossStorageConfigDto 存储配置查询条件
     * @return 不包含凭据的存储配置列表
     */
    @ApiOperation(value = "平台OSS存储配置列表查询", httpMethod = "POST", response = OssStorageConfigVO.class)
    @PostMapping("/list")
    public List<OssStorageConfigVO> ossStorageConfigList(
            @RequestBody OssStorageConfigDTO ossStorageConfigDto) {
        return ossStorageManagementService.list(ossStorageConfigDto);
    }

    /**
     * 按主键读取存储配置管理信息。
     *
     * @param id 记录主键
     * @return 不包含凭据的存储配置
     */
    @ApiOperation(value = "平台OSS存储配置详情查询", httpMethod = "GET", response = OssStorageConfigVO.class)
    @GetMapping("/getById")
    public OssStorageConfigVO getOssStorageConfigById(@RequestParam("id") Long id) {
        return ossStorageManagementService.getById(id);
    }

    /**
     * 创建存储配置并登记发布任务，凭据仅作为写入参数。
     *
     * @param ossStorageConfigSaveDto 存储配置新增参数及瞬时凭据
     * @return 受影响目标的发布入队回执
     */
    @ApiOperation(
            value = "平台OSS存储配置新增",
            httpMethod = "POST",
            response = OssPublicationReceiptVO.class)
    @PostMapping("/save")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.OSS_STORAGE_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public OssPublicationReceiptVO saveOssStorageConfig(
            @Validated @RequestBody OssStorageConfigSaveDTO ossStorageConfigSaveDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.OSS_STORAGE_CONFIG_WRITE, "new",
                Collections.singletonMap("id", "new"));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> receipt(ossStorageManagementService.save(ossStorageConfigSaveDto.command())));
    }

    /**
     * 按乐观锁版本修改存储配置并登记发布任务。
     *
     * @param ossStorageConfigUpdateDto 存储配置修改参数及乐观锁版本
     * @return 受影响目标的发布入队回执
     */
    @ApiOperation(
            value = "平台OSS存储配置修改",
            httpMethod = "POST",
            response = OssPublicationReceiptVO.class)
    @PostMapping("/update")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.OSS_STORAGE_CONFIG_WRITE)
    @AdminPermission("platform:admin")
    public OssPublicationReceiptVO updateOssStorageConfig(
            @Validated @RequestBody OssStorageConfigUpdateDTO ossStorageConfigUpdateDto) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.OSS_STORAGE_CONFIG_WRITE, String.valueOf(ossStorageConfigUpdateDto.getId()),
                Collections.singletonMap("id", String.valueOf(ossStorageConfigUpdateDto.getId())));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> receipt(ossStorageManagementService.save(ossStorageConfigUpdateDto.command())));
    }

    /**
     * 删除版本匹配且未被引用的存储配置。
     *
     * @param id      记录主键
     * @param version 当前记录或任务的乐观锁版本
     * @return 删除后的发布回执
     */
    @ApiOperation(
            value = "平台OSS存储配置删除",
            httpMethod = "DELETE",
            response = OssPublicationReceiptVO.class)
    @DeleteMapping("/delete")
    @SensitiveOperationGuarded("OSS_STORAGE_CONFIG_DELETE")
    @AdminPermission("platform:admin")
    public OssPublicationReceiptVO deleteOssStorageConfig(
            @RequestParam("id") Long id, @RequestParam("version") Long version) {
        // 廉价校验前置：存在性在证据消费前确认（版本冲突/被引用校验在服务内，消费后失败=重新验证，已记录）。
        ArgumentAssert.notNull(ossStorageManagementService.getById(id), "配置不存在");
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("id", String.valueOf(id));
        params.put("version", String.valueOf(version));
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.OSS_STORAGE_CONFIG_DELETE, String.valueOf(id), params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> receipt(ossStorageManagementService.delete(id, version)));
    }

    /**
     * 为已登记目标重新生成并入队配置快照。
     *
     * @return 各目标发布入队回执
     */
    @ApiOperation(
            value = "平台OSS配置发布任务刷新",
            httpMethod = "POST",
            response = OssPublicationReceiptVO.class)
    @PostMapping("/refresh-nacos")
    public OssPublicationReceiptVO refreshNacos() {
        return receipt(ossStorageManagementService.refresh());
    }

    /**
     * 读取管理发布状态，实际生效情况按目标分别查询。
     *
     * @return 管理发布状态
     */
    @ApiOperation(value = "平台OSS发布状态查询", httpMethod = "GET", response = OssPublicationStatus.class)
    @GetMapping("/publication-status")
    public OssPublicationStatus publicationStatus() {
        return ossStorageManagementService.publicationStatus();
    }

    /**
     * 登记桶检查或创建任务，不在HTTP事务内访问供应商。
     *
     * @param ossBucketCheckSaveDto 配置ID及桶检查操作类型
     * @return 已登记的桶操作任务状态
     */
    @ApiOperation(
            value = "平台OSS桶检查任务新增",
            httpMethod = "POST",
            response = OssBucketCheckStatus.class)
    @PostMapping("/bucket-check/save")
    public OssBucketCheckStatus saveOssBucketCheck(
            @RequestBody OssBucketCheckSaveDTO ossBucketCheckSaveDto) {
        return ossBucketManagementService.request(
                ossBucketCheckSaveDto.getConfigId(),
                ossBucketCheckSaveDto.getExpectedRevision(),
                ossBucketCheckSaveDto.getOperationType());
    }

    /**
     * 读取指定配置最近的桶检查结果及版本有效性。
     *
     * @param configId 全局存储配置ID
     * @return 最近检查状态，无任务时返回null
     */
    @ApiOperation(value = "平台OSS最近桶检查查询", httpMethod = "GET", response = OssBucketCheckStatus.class)
    @GetMapping("/bucket-check/latest")
    public OssBucketCheckStatus latestOssBucketCheck(@RequestParam("configId") Long configId) {
        return ossBucketManagementService.latest(configId);
    }

    private OssPublicationReceiptVO receipt(OssPublicationReceipt receipt) {
        return OssPublicationReceiptVO.from(receipt);
    }
}
