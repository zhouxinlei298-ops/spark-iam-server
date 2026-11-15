package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;

import java.io.Serializable;
import java.util.TreeMap;

import lombok.Data;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;

/**
 * 短信发送上下文
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@Accessors(chain = true)
public class SmsSendContext implements Serializable {

    private static final long serialVersionUID = 3674229946124224766L;
    private String mobile;
    private SmsTemplateEnum smsTemplateEnum;
    private String smsTemplateId;
    private String sign;
    private TreeMap<String, Object> templateParams;
    private String templateContent;
    private SmsRecord smsRecord;

}
