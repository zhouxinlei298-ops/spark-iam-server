package org.apollo.oauth.administration.platform.application.service.sms;

import cn.hutool.core.text.StrFormatter;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Sets;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.platform.infrastructure.entity.SmsRecord;
import org.apollo.oauth.administration.shared.infrastructure.manager.DataGatewayManager;
import org.apollo.oauth.sharedkernel.messaging.SmsPlatformEnum;
import org.apollo.oauth.sharedkernel.messaging.SmsTemplateTypeEnum;
import org.apollo.open.docking.entity.SmsRecordResponse;
import org.apollo.open.docking.entity.SmsSendRequest;
import org.apollo.open.docking.enums.SmsTemplateEnum;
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
    private DataGatewayManager dataGatewayManager;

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
        ArgumentAssert.notNull(dataGatewayManager, "短信中转服务未配置");
        SmsSendRequest smsSendRequest = new SmsSendRequest();
        smsSendRequest.setRequestId(buildRequestId(context.getMobile(), context.getSmsTemplateType()));
        smsSendRequest.setPhones(Sets.newHashSet(context.getMobile()));
        smsSendRequest.setSmsTemplate(convertTransitTemplate(context.getSmsTemplateType()).name());
        smsSendRequest.setTemplateParams(context.getTemplateParams());
        SmsRecordResponse smsRecordResponse = dataGatewayManager.sendMessage(smsSendRequest);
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

    private String buildRequestId(String mobile, SmsTemplateTypeEnum smsTemplateTypeEnum) {
        return StrFormatter.format("{}:{}:{}", mobile, smsTemplateTypeEnum.name(), System.currentTimeMillis());
    }

    private SmsTemplateEnum convertTransitTemplate(SmsTemplateTypeEnum smsTemplateTypeEnum) {
        if (SmsTemplateTypeEnum.REGISTER == smsTemplateTypeEnum) {
            return SmsTemplateEnum.REGISTER;
        }
        if (SmsTemplateTypeEnum.FORGOT_PASSWORD == smsTemplateTypeEnum) {
            return SmsTemplateEnum.FORGOT_PASSWORD;
        }
        if (SmsTemplateTypeEnum.CHANGE_PHONE == smsTemplateTypeEnum) {
            return SmsTemplateEnum.CHANGE_PHONE;
        }
        return SmsTemplateEnum.MFA_SMS;
    }
}
