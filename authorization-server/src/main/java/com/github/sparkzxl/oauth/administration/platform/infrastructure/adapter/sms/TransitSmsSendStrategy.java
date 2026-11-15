package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter.sms;

import com.github.sparkzxl.oauth.administration.platform.application.model.SmsSendContext;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsSendStrategy;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;

import cn.hutool.core.text.StrFormatter;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Sets;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsPlatformEnum;
import org.apollo.data.gateway.entity.SmsRecordResponse;
import org.apollo.data.gateway.entity.SmsSendRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 中转短信发送策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
public class TransitSmsSendStrategy implements SmsSendStrategy {

    @Autowired(required = false)
    private DataSmsManager dataSmsManager;

    /**
     * {@inheritDoc}
     */
    @Override
    public SmsPlatformEnum supportPlatform() {
        return SmsPlatformEnum.TRANSIT;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void send(SmsSendContext context) {
        ArgumentAssert.notNull(dataSmsManager, "短信中转服务未配置");
        SmsSendRequest smsSendRequest = new SmsSendRequest();
        smsSendRequest.setRequestId(buildRequestId(context.getMobile(), context.getSmsTemplateEnum()));
        smsSendRequest.setPhones(Sets.newHashSet(context.getMobile()));
        smsSendRequest.setSmsTemplate(convertToGatewayTemplate(context.getSmsTemplateEnum()).name());
        smsSendRequest.setTemplateParams(context.getTemplateParams());
        SmsRecordResponse smsRecordResponse = dataSmsManager.sendMessage(smsSendRequest);
        SmsRecord smsRecord = context.getSmsRecord();
        if (ObjectUtils.isEmpty(smsRecordResponse)) {
            smsRecord.setStatus(-1);
            smsRecord.setSmsResult("短信中转服务未返回结果");
            return;
        }
        smsRecord.setStatus(smsRecordResponse.getStatus());
        smsRecord.setSmsResult(smsRecordResponse.getSmsResult());
        if (StringUtils.isNotBlank(smsRecordResponse.getContext())) {
            smsRecord.setContext(smsRecordResponse.getContext());
        }
    }

    private String buildRequestId(String mobile, SmsTemplateEnum smsTemplateEnum) {
        return StrFormatter.format("{}:{}:{}", mobile, smsTemplateEnum.name(), System.currentTimeMillis());
    }

    private org.apollo.data.gateway.enums.SmsTemplateEnum convertToGatewayTemplate(SmsTemplateEnum template) {
        if (SmsTemplateEnum.REGISTER == template) {
            return org.apollo.data.gateway.enums.SmsTemplateEnum.REGISTER;
        }
        if (SmsTemplateEnum.FORGOT_PASSWORD == template) {
            return org.apollo.data.gateway.enums.SmsTemplateEnum.FORGOT_PASSWORD;
        }
        if (SmsTemplateEnum.CHANGE_PHONE == template) {
            return org.apollo.data.gateway.enums.SmsTemplateEnum.CHANGE_PHONE;
        }
        return org.apollo.data.gateway.enums.SmsTemplateEnum.MFA_SMS;
    }
}
