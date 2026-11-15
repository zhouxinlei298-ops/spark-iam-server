package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter.sms;

import org.apollo.data.gateway.client.DataSmsOperations;
import org.apollo.data.gateway.entity.DR;
import org.apollo.data.gateway.entity.SmsRecordResponse;
import org.apollo.data.gateway.entity.SmsSendRequest;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DataSmsProperties;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.exception.ThirdPartyException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 对接平台接口管理
 *
 * @author leo
 * @since 2024-10-10 10:40:38
 */
@Component
public class DataSmsManager {

    private final DataSmsOperations dataSmsOperations;

    private final DataSmsProperties dataSmsProperties;

    public DataSmsManager(ObjectProvider<DataSmsOperations> dataSmsOperationsProvider,
            DataSmsProperties dataSmsProperties) {
        this.dataSmsOperations = dataSmsOperationsProvider.getIfAvailable();
        this.dataSmsProperties = dataSmsProperties;
    }


    /**
     * 发送短信
     *
     * @param request 短信发送请求对象
     * @return 处理结果
     */
    public SmsRecordResponse sendMessage(SmsSendRequest request) {
        if (dataSmsOperations == null || !StringUtils.hasText(dataSmsProperties.getTenantId())) {
            throw new ThirdPartyException("DATA_GATEWAY_SMS_UNAVAILABLE", "短信中转服务未配置");
        }
        DR<SmsRecordResponse> result = dataSmsOperations.sendMessage(dataSmsProperties.getTenantId(), request);
        if (result.isSuccess()) {
            return result.getResult();
        }
        throw new ThirdPartyException("DATA_GATEWAY_SMS_ERROR", result.getErrorMessage());
    }

}
