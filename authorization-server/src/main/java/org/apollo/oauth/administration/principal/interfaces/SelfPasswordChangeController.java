package org.apollo.oauth.administration.principal.interfaces;

import com.github.sparkzxl.web.annotation.ResponseResult;
import javax.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.apollo.oauth.administration.principal.application.service.SelfPasswordChangeApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 已登录用户的密码变更，不接受用户 ID 或租户 ID。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 14:13:56
 */
@RestController
@ResponseResult
@RequiredArgsConstructor
@RequestMapping({"/me/password", "/admin/personal/password"})
public class SelfPasswordChangeController {

    private final SelfPasswordChangeApplicationService service;

    /**
     * 发送编码。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @PostMapping("/code")
    public boolean sendCode(@Validated @RequestBody CodeRequest request) {
        return service.sendCode(request.getPhoneNumber());
    }

    /**
     * 变更密码。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @PostMapping
    public boolean changePassword(@Validated @RequestBody ChangeRequest request) {
        return service.changePassword(request.getPhoneNumber(), request.getVerificationCode(), request.getPassword());
    }

    /**
     * 编码请求参数。
     *
     * @author zhouxinlei
     * @since 2026-10-06
     */
    @Getter
    @Setter
    public static class CodeRequest {
        @NotEmpty
        private String phoneNumber;
    }

    /**
     * 变更请求参数。
     *
     * @author zhouxinlei
     * @since 2026-10-06
     */
    @Getter
    @Setter
    public static class ChangeRequest extends CodeRequest {
        @NotEmpty
        private String verificationCode;
        @NotEmpty
        private String password;
    }
}
