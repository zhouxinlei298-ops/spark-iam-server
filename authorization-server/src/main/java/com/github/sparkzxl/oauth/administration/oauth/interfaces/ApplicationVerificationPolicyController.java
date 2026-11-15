package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationVerificationPolicyAdministrationService;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyVO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 应用附加验证策略管理接口。
 * </p>
 * <p>
 * 直接管理 0020 迁移后的 {@code sys_application_verification_policy}，不恢复已退役的
 * {@code /admin/application/mfa/**} 旧路由。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Api(tags = "应用附加验证策略管理")
@ResponseResult
@RestController
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequestMapping("/admin/application/verification-policy")
public class ApplicationVerificationPolicyController {

    private final ApplicationVerificationPolicyAdministrationService service;

    /**
     * 创建控制器。
     *
     * @param service 策略管理服务
     */
    public ApplicationVerificationPolicyController(ApplicationVerificationPolicyAdministrationService service) {
        this.service = service;
    }

    /**
     * get（按应用ID）。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    @ApiOperation("按应用查询附加验证策略")
    @GetMapping("/getByAppId")
    public ResponseEntity<ApplicationVerificationPolicyVO> getByAppId(@RequestParam("appId") String appId) {
        ApplicationVerificationPolicyDefinition definition = service.find(appId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(definition == null ? null : ApplicationVerificationPolicyVO.from(definition));
    }

    /**
     * 更新。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    @ApiOperation("更新应用附加验证策略")
    @PostMapping("/update")
    public ApplicationVerificationPolicyVO update(@Validated @RequestBody ApplicationVerificationPolicyUpdateDTO request) {
        return ApplicationVerificationPolicyVO.from(service.update(request.command()));
    }
}
