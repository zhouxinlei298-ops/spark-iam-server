package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.application.PasskeyManagementService;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyRegistrationDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyRenameDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyCredentialVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyRegistrationOptionsVO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 已登录用户的 Passkey 凭据管理接口。
 * </p>
 * <p>
 * 接口层只负责 HTTP 合同与展示模型转换：响应体由本层 DTO 承载，不直接暴露应用层内部视图对象。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Api(tags = "Passkey 凭据管理")
@ResponseResult
@RestController
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequestMapping("/me/passkeys")
public class PasskeyManagementController {

    private final PasskeyManagementService service;

    /**
     * 创建 Passkey 凭据管理控制器。
     *
     * @param service Passkey 凭据管理服务
     */
    public PasskeyManagementController(PasskeyManagementService service) {
        this.service = service;
    }

    /**
     * 注册选项。
     *
     * @return 处理结果
     */
    @ApiOperation("发起 Passkey 注册")
    @PostMapping("/registration/options")
    public ResponseEntity<PasskeyRegistrationOptionsVO> registrationOptions() {
        PasskeyManagementService.PasskeyRegistrationOptions options = service.startRegistration();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new PasskeyRegistrationOptionsVO(options.getChallengeId(), options.getPublicKey(),
                        options.getExpiresAt()));
    }

    /**
     * 注册。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation("完成 Passkey 注册")
    @PostMapping("/registration")
    public PasskeyCredentialVO register(@RequestBody PasskeyRegistrationDTO request) {
        return credential(service.completeRegistration(request.command()));
    }

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查询当前用户的 Passkey")
    @GetMapping
    public List<PasskeyCredentialVO> list() {
        return service.list().stream()
                .map(PasskeyManagementController::credential)
                .collect(Collectors.toList());
    }

    /**
     * 重命名。
     *
     * @param id      主键ID
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation("重命名当前用户的 Passkey")
    @PatchMapping("/{id}")
    public Boolean rename(@PathVariable long id, @RequestBody PasskeyRenameDTO request) {
        return service.rename(id, request.getDeviceName());
    }

    /**
     * 撤销。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation("撤销当前用户的 Passkey")
    @DeleteMapping("/{id}")
    public Boolean revoke(@PathVariable long id) {
        return service.revoke(id);
    }

    /**
     * 禁用。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation("停用当前用户的 Passkey")
    @PostMapping("/{id}/disable")
    public Boolean disable(@PathVariable long id) {
        return service.disable(id);
    }

    /**
     * 启用。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation("启用当前用户的 Passkey")
    @PostMapping("/{id}/enable")
    public Boolean enable(@PathVariable long id) {
        return service.enable(id);
    }

    private static PasskeyCredentialVO credential(PasskeyManagementService.PasskeyCredentialView view) {
        return new PasskeyCredentialVO(view.getId(), view.getDeviceName(), view.getRpId(), view.getStatus(),
                view.getLastUsedAt(), view.getCreatedAt(), view.isBackupEligible(), view.isBackupState(),
                view.isCloneWarning(), view.getAaguid(), view.getAttestationType(), view.getAttestationFormat(),
                view.getTransports(), view.getCloneWarningAt());
    }
}
