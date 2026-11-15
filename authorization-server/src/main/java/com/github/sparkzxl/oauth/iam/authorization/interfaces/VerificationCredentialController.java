package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.application.RecoveryCodeManagementService;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationCapabilityService;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationCredentialManagementService;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SmsEnrollmentConfirmDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SmsEnrollmentStartDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SmsEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.RecoveryCodeBatchVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.RecoveryCodeStatusVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentConfirmDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.VerificationCapabilityVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.VerificationCredentialVO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 已登录用户的附加验证凭据管理接口。
 * </p>
 * <p>
 * 接口层只负责 HTTP 合同与展示模型转换：响应体由本层 DTO 承载，不直接暴露应用层内部视图对象。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Api(tags = "附加验证凭据管理")
@ResponseResult
@RestController
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequestMapping("/me/verification-credentials")
public class VerificationCredentialController {

    private final VerificationCredentialManagementService service;
    private final RecoveryCodeManagementService recoveryCodeService;
    private final VerificationCapabilityService capabilityService;

    /**
     * 创建附加验证凭据管理控制器。
     *
     * @param service             附加验证凭据管理服务
     * @param recoveryCodeService 恢复码管理服务
     * @param capabilityService   可用附加验证方式查询服务
     */
    public VerificationCredentialController(VerificationCredentialManagementService service,
                                            RecoveryCodeManagementService recoveryCodeService,
                                            VerificationCapabilityService capabilityService) {
        this.service = service;
        this.recoveryCodeService = recoveryCodeService;
        this.capabilityService = capabilityService;
    }

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查询当前用户的附加验证凭据")
    @GetMapping
    public List<VerificationCredentialVO> list() {
        return service.list().stream()
                .map(VerificationCredentialController::credential)
                .collect(Collectors.toList());
    }

    /**
     * 能力。
     *
     * @return 处理结果
     */
    @ApiOperation("查询当前用户可用的附加验证方式")
    @GetMapping("/capabilities")
    public VerificationCapabilityVO capabilities() {
        List<String> applicableMethods = capabilityService.applicableMethods().stream()
                .map(VerificationMethod::value)
                .collect(Collectors.toList());
        return new VerificationCapabilityVO().setMethods(applicableMethods);
    }

    /**
     * 开始tp登记。
     *
     * @return 处理结果
     */
    @ApiOperation("发起 TOTP 绑定")
    @PostMapping("/totp/enrollment")
    public ResponseEntity<TotpEnrollmentVO> startTotpEnrollment() {
        VerificationCredentialManagementService.TotpEnrollmentView enrollment = service.startTotpEnrollment();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TotpEnrollmentVO(enrollment.getInstanceId(), enrollment.getOtpAuthUri()));
    }

    /**
     * 确认tp登记。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation("确认 TOTP 绑定")
    @PostMapping("/totp/enrollment/confirm")
    public Boolean confirmTotpEnrollment(@Validated @RequestBody TotpEnrollmentConfirmDTO request) {
        return service.confirmTotpEnrollment(request.getCode());
    }

    /**
     * 禁用。
     *
     * @param verificationMethod verificationMethod参数
     * @param instanceId         instanceID
     * @return 是否成功
     */
    @ApiOperation("停用当前用户的附加验证凭据")
    @DeleteMapping
    public Boolean disable(@RequestParam("verificationMethod") String verificationMethod,
                           @RequestParam(value = "instanceId", required = false) String instanceId) {
        return service.disable(verificationMethod, instanceId);
    }

    /**
     * 开始短信登记。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation("发起短信手机号绑定")
    @PostMapping("/sms/enrollment")
    public ResponseEntity<SmsEnrollmentVO> startSmsEnrollment(
            @Validated @RequestBody SmsEnrollmentStartDTO request) {
        VerificationCredentialManagementService.SmsEnrollmentView enrollment =
                service.startSmsEnrollment(request.getPhoneNumber());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new SmsEnrollmentVO(enrollment.getInstanceId(), enrollment.getTargetMasked()));
    }

    /**
     * 确认短信登记。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation("确认短信手机号绑定")
    @PostMapping("/sms/enrollment/confirm")
    public Boolean confirmSmsEnrollment(@Validated @RequestBody SmsEnrollmentConfirmDTO request) {
        return service.confirmSmsEnrollment(request.getCode());
    }

    /**
     * 生成Recovery编码。
     *
     * @return 处理结果
     */
    @ApiOperation("重新生成恢复码，返回仅展示一次的明文批次")
    @PostMapping("/recovery-codes")
    public ResponseEntity<RecoveryCodeBatchVO> generateRecoveryCodes() {
        RecoveryCodeManagementService.RecoveryCodeBatchView batch = recoveryCodeService.generate();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new RecoveryCodeBatchVO(batch.getCodes(), batch.getGeneratedAt()));
    }

    /**
     * recovery编码状态。
     *
     * @return 处理结果
     */
    @ApiOperation("查询当前用户剩余可用的恢复码数量")
    @GetMapping("/recovery-codes")
    public RecoveryCodeStatusVO recoveryCodeStatus() {
        return new RecoveryCodeStatusVO(recoveryCodeService.status().getActiveCount());
    }

    /**
     * 撤销Recovery编码。
     *
     * @return 受影响行数
     */
    @ApiOperation("撤销当前用户全部未使用的恢复码")
    @DeleteMapping("/recovery-codes")
    public Integer revokeRecoveryCodes() {
        return recoveryCodeService.revokeAll();
    }

    private static VerificationCredentialVO credential(
            VerificationCredentialManagementService.VerificationCredentialView view) {
        return new VerificationCredentialVO(view.getVerificationMethod(), view.getInstanceId(),
                view.getDisplayName(), view.getTargetMasked(), view.getStatus(), view.getVerifiedAt(),
                view.getLastUsedAt(), view.isPendingConfirmation());
    }
}
