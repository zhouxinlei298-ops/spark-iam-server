package org.apollo.oauth.administration.shared.infrastructure.manager;

import cn.hutool.core.text.StrFormatter;
import com.github.sparkzxl.core.json.JsonUtils;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.shared.domain.constant.enums.ThirdPartyEnum;
import org.apollo.oauth.administration.shared.infrastructure.exception.ThirdPartyException;
import org.apollo.open.docking.client.ApiDockingClient;
import org.apollo.open.docking.entity.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 对接平台接口管理
 *
 * @author leo
 * @since 2024-10-10 10:40:38
 */
@Slf4j
@Component
public class DataGatewayManager {

    @Autowired(required = false)
    private ApiDockingClient apiDockingClient;

    /**
     * 第三方推送数据到数据集成平台的接口V2
     *
     * @param request 请求参数
     * @param appId   应用ID
     * @return String
     */
    public String pushDataV2(String appId, OpenApiSignRequest request) {
        DR<String> result = apiDockingClient.pushDataV2(appId, request);
        log.info("数据推送结果：{}", JsonUtils.getJson().toJson(result));
        if (result.isSuccess()) {
            return result.getResult();
        }
        throw new ThirdPartyException(ThirdPartyEnum.DATA_GATEWAY_ERROR.getErrorCode(),
                StrFormatter.format(ThirdPartyEnum.DATA_GATEWAY_ERROR.getErrorMsg(), result.getErrorMessage()));
    }


    /**
     * 发送短信
     *
     * @param request 短信发送请求对象
     * @return 处理结果
     */
    public SmsRecordResponse sendMessage(SmsSendRequest request) {
        DR<SmsRecordResponse> result = apiDockingClient.sendMessage(request);
        if (result.isSuccess()) {
            return result.getResult();
        }
        throw new ThirdPartyException(ThirdPartyEnum.DATA_GATEWAY_ERROR.getErrorCode(), result.getErrorMessage());
    }

    /**
     * 批量发送短信
     *
     * @param batchRequest 批量发送短信请求对象
     * @return List<SmsRecordResponse>
     */
    public List<SmsRecordResponse> sendBatchMessage(SmsSendBatchRequest batchRequest) {
        DR<List<SmsRecordResponse>> result = apiDockingClient.sendBatchMessage(batchRequest);
        if (result.isSuccess()) {
            return result.getResult();
        }
        throw new ThirdPartyException(ThirdPartyEnum.DATA_GATEWAY_ERROR.getErrorCode(), result.getErrorMessage());
    }

}
