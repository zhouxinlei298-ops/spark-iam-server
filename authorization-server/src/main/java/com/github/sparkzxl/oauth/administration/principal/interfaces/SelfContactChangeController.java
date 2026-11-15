package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.service.SelfContactChangeApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 登录用户联系方式自服务变更控制器
 * </p>
 * <p>独立于普通资料控制器；所有方法不接收用户 ID，当前主体由应用服务从认证上下文读取。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@RestController
@ResponseResult
@RequiredArgsConstructor
@RequestMapping("/me/contact")
@Api(tags = {"登录用户联系方式变更"})
public class SelfContactChangeController {

    private final SelfContactChangeApplicationService selfContactChangeApplicationService;

    /**
     * 发送手机号编号变更编码。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "发送登录用户手机号变更验证码", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录用户手机号变更验证码发送")
    @PostMapping("/phone/code")
    public Boolean sendPhoneNumberChangeCode(@Validated @RequestBody PhoneNumberChangeCodeRequest request) {
        return selfContactChangeApplicationService.sendPhoneNumberChangeCode(request);
    }

    /**
     * 变更手机号编号。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "变更登录用户手机号", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录用户手机号变更")
    @PostMapping("/phone")
    public Boolean changePhoneNumber(@Validated @RequestBody PhoneNumberChangeRequest request) {
        return selfContactChangeApplicationService.changePhoneNumber(request);
    }

    /**
     * 发送邮箱地址变更编码。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "发送登录用户邮箱变更验证码", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录用户邮箱变更验证码发送")
    @PostMapping("/email/code")
    public Boolean sendEmailAddressChangeCode(
            @Validated @RequestBody EmailAddressChangeCodeRequest request) {
        return selfContactChangeApplicationService.sendEmailAddressChangeCode(request);
    }

    /**
     * 变更邮箱地址。
     *
     * @param request 请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "变更登录用户邮箱", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录用户邮箱变更")
    @PostMapping("/email")
    public Boolean changeEmailAddress(@Validated @RequestBody EmailAddressChangeRequest request) {
        return selfContactChangeApplicationService.changeEmailAddress(request);
    }
}
