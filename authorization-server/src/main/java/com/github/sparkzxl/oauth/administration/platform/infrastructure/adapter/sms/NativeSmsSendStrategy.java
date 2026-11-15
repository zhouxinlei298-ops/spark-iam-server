package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter.sms;

import com.github.sparkzxl.oauth.administration.platform.application.model.SmsSendContext;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsSendStrategy;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.sms.entity.SmsResult;
import com.github.sparkzxl.sms.request.SendSmsReq;
import com.github.sparkzxl.sms.service.ISmsService;
import com.google.common.collect.Sets;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsPlatformEnum;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 原生短信发送策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
public class NativeSmsSendStrategy implements SmsSendStrategy {

    @Autowired(required = false)
    private ISmsService smsService;

    /**
     * {@inheritDoc}
     */
    @Override
    public SmsPlatformEnum supportPlatform() {
        return SmsPlatformEnum.NATIVE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void send(SmsSendContext context) {
        ArgumentAssert.isFalse(smsService == null, "短信服务未配置");
        ArgumentAssert.isFalse(StringUtils.isBlank(context.getSign()), "短信签名未配置");
        SendSmsReq sendSmsReq = new SendSmsReq();
        sendSmsReq.setPhones(Sets.newHashSet(context.getMobile()));
        sendSmsReq.setTemplateParams(context.getTemplateParams());
        sendSmsReq.setTemplateId(context.getSmsTemplateId());
        sendSmsReq.setSign(context.getSign());
        sendSmsReq.setTemplateContent(context.getTemplateContent());
        SmsResult smsResult = smsService.sendSms(sendSmsReq);
        SmsRecord smsRecord = context.getSmsRecord();
        if (smsResult != null && Boolean.TRUE.equals(smsResult.getIsSuccess())) {
            smsRecord.setStatus(1);
        } else {
            smsRecord.setStatus(-1);
        }
        smsRecord.setSmsResult(smsResult == null ? "短信服务未返回结果" : smsResult.getResponse());
    }
}
