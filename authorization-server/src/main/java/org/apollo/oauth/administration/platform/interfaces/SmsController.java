package org.apollo.oauth.administration.platform.interfaces;

import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.domain.model.SmsTemplateEnum;
import org.apollo.oauth.administration.platform.application.port.SmsApiService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 短信API管理
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:20:23
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/openapi/sms")
@Valid
@Api(tags = {"短信API管理"})
public class SmsController {

    @Resource
    private SmsApiService smsApiService;

    /**
     * 发送Verification编码。
     *
     * @param mobile  手机号参数
     * @param smsTemplateEnum 短信类型参数
     * @return 处理结果
     */
    @ApiOperation(value = "发送验证码")
    @GetMapping("/sendVerificationCode")
    public Boolean sendVerificationCode(@RequestParam String mobile,
                                        @RequestParam SmsTemplateEnum smsTemplateEnum) {
        return smsApiService.sendVerificationCode(mobile, smsTemplateEnum);
    }

}
