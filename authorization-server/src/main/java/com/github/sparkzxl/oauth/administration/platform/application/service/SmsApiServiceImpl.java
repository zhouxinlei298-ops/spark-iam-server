package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.RandomUtil;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.sms.autoconfigure.SmsProperties;
import com.google.common.collect.Maps;
import java.time.Duration;
import java.util.List;
import java.util.TreeMap;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.SmsSendContext;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsSendStrategy;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.SmsRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.SmsParamConstant;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SmsPlatformProperties;
import com.github.sparkzxl.oauth.sharedkernel.common.PhoneNumberUtil;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsPlatformEnum;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 短信发送 服务实现类
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:20:06
 */
@Slf4j
@Service
public class SmsApiServiceImpl implements SmsApiService {

    @Autowired
    private RedisOps redisOps;
    @Autowired
    private SmsRecordRepository smsRecordRepository;
    @Autowired(required = false)
    private SmsProperties smsProperties;
    @Autowired
    private SmsPlatformProperties smsPlatformProperties;
    @Autowired
    private List<SmsSendStrategy> smsSendStrategyList;
    @Autowired
    private CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean sendVerificationCode(String mobile, SmsTemplateEnum smsTemplateTypeEnum) {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notBlank(mobile, "手机号不能为空");
        mobile = mobile.trim();
        ArgumentAssert.isTrue(PhoneNumberUtil.isValidMobile(mobile), "手机号格式不正确");
        ArgumentAssert.notNull(smsTemplateTypeEnum, "短信模板类型不为空");
        String cacheKey = StrFormatter.format(OauthConstant.SMS_CODE_CACHE_KEY, tenantId, mobile, smsTemplateTypeEnum.name());
        boolean sendSms = ObjectUtils.isNotEmpty(smsProperties) && smsProperties.isEnabled();
        String smsCode = sendSms ? RandomUtil.randomNumbers(6) : "000000";
        String sign = sendSms ? smsProperties.getSign() : "模拟";
        Object verificationCode = redisOps.get(cacheKey);
        ArgumentAssert.isNull(verificationCode, "短信发送超频,请稍后重试");
        String smsTemplateId = smsTemplateTypeEnum.getId();
        TreeMap<String, Object> templateParams = Maps.newTreeMap();
        templateParams.put(SmsParamConstant.CODE, smsCode);
        String templateContent = StrFormatter.format(smsTemplateTypeEnum.getTemplate(), sign, smsCode);
        SmsRecord smsRecord = buildSmsRecord(mobile, smsTemplateTypeEnum, smsTemplateId, templateParams, templateContent);
        if (sendSms) {
            SmsSendContext smsSendContext = buildSmsSendContext(mobile, smsTemplateTypeEnum, smsTemplateId, sign, templateParams, templateContent, smsRecord);
            getStrategy(smsPlatformProperties.getPlatform()).send(smsSendContext);
            if (Integer.valueOf(1).equals(smsRecord.getStatus())) {
                redisOps.setEx(cacheKey, smsCode, Duration.ofMinutes(1));
                log.info("手机号为【{}】的{}短信验证码发送成功", mobile, smsTemplateTypeEnum.name());
            }
        } else {
            redisOps.setEx(cacheKey, smsCode, Duration.ofMinutes(1));
            smsRecord.setStatus(1);
            smsRecord.setSmsResult("模拟发送成功");
        }
        smsRecordRepository.save(smsRecord);
        return true;
    }

    private SmsRecord buildSmsRecord(String mobile,
                                     SmsTemplateEnum smsTemplateTypeEnum,
                                     String smsTemplateId,
                                     TreeMap<String, Object> templateParams,
                                     String templateContent) {
        SmsRecord smsRecord = new SmsRecord();
        smsRecord.setTitle(smsTemplateTypeEnum.getDesc());
        smsRecord.setType(smsTemplateId);
        smsRecord.setTypeName(smsTemplateTypeEnum.getDesc());
        smsRecord.setTemplateParam(JsonUtils.getJson().toJson(templateParams));
        smsRecord.setContext(templateContent);
        smsRecord.setReceiver(mobile);
        return smsRecord;
    }

    private SmsSendContext buildSmsSendContext(String mobile,
                                               SmsTemplateEnum smsTemplateEnum,
                                               String smsTemplateId,
                                               String sign,
                                               TreeMap<String, Object> templateParams,
                                               String templateContent,
                                               SmsRecord smsRecord) {
        return new SmsSendContext()
                .setMobile(mobile)
                .setSmsTemplateEnum(smsTemplateEnum)
                .setSmsTemplateId(smsTemplateId)
                .setSign(sign)
                .setTemplateParams(templateParams)
                .setTemplateContent(templateContent)
                .setSmsRecord(smsRecord);
    }

    private SmsSendStrategy getStrategy(SmsPlatformEnum platform) {
        SmsPlatformEnum targetPlatform = platform == null ? SmsPlatformEnum.NATIVE : platform;
        SmsSendStrategy matchedStrategy = null;
        for (SmsSendStrategy smsSendStrategy : smsSendStrategyList) {
            if (targetPlatform == smsSendStrategy.supportPlatform()) {
                matchedStrategy = smsSendStrategy;
                break;
            }
        }
        ArgumentAssert.notNull(matchedStrategy, "短信平台策略未配置");
        return matchedStrategy;
    }
}
