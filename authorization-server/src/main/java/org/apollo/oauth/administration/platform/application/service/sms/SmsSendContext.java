package org.apollo.oauth.administration.platform.application.service.sms;

import java.util.TreeMap;
import org.apollo.oauth.administration.platform.infrastructure.entity.SmsRecord;
import org.apollo.oauth.sharedkernel.messaging.SmsTemplateTypeEnum;

/**
 * 短信发送上下文
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public class SmsSendContext {

    private String mobile;
    private SmsTemplateTypeEnum smsTemplateType;
    private String smsTemplateId;
    private String sign;
    private TreeMap<String, Object> templateParams;
    private String templateContent;
    private SmsRecord smsRecord;

    /**
     * 获取手机号。
     *
     * @return 字符串结果
     */
    public String getMobile() {
        return mobile;
    }

    /**
     * 设置手机号。
     *
     * @param mobile 手机号参数
     * @return 处理结果
     */
    public SmsSendContext setMobile(String mobile) {
        this.mobile = mobile;
        return this;
    }

    /**
     * 获取短信模板类型。
     *
     * @return 处理结果
     */
    public SmsTemplateTypeEnum getSmsTemplateType() {
        return smsTemplateType;
    }

    /**
     * 设置短信模板类型。
     *
     * @param smsTemplateType 短信模板类型参数
     * @return 处理结果
     */
    public SmsSendContext setSmsTemplateType(SmsTemplateTypeEnum smsTemplateType) {
        this.smsTemplateType = smsTemplateType;
        return this;
    }

    /**
     * 获取短信模板ID。
     *
     * @return 字符串结果
     */
    public String getSmsTemplateId() {
        return smsTemplateId;
    }

    /**
     * 设置短信模板ID。
     *
     * @param smsTemplateId 短信模板ID
     * @return 处理结果
     */
    public SmsSendContext setSmsTemplateId(String smsTemplateId) {
        this.smsTemplateId = smsTemplateId;
        return this;
    }

    /**
     * 获取Sign。
     *
     * @return 字符串结果
     */
    public String getSign() {
        return sign;
    }

    /**
     * 设置Sign。
     *
     * @param sign sign参数
     * @return 处理结果
     */
    public SmsSendContext setSign(String sign) {
        this.sign = sign;
        return this;
    }

    /**
     * 获取模板参数。
     *
     * @return 键值对结果
     */
    public TreeMap<String, Object> getTemplateParams() {
        return templateParams;
    }

    /**
     * 设置模板参数。
     *
     * @param templateParams 模板参数参数
     * @return 处理结果
     */
    public SmsSendContext setTemplateParams(TreeMap<String, Object> templateParams) {
        this.templateParams = templateParams;
        return this;
    }

    /**
     * 获取模板内容。
     *
     * @return 字符串结果
     */
    public String getTemplateContent() {
        return templateContent;
    }

    /**
     * 设置模板内容。
     *
     * @param templateContent 模板内容参数
     * @return 处理结果
     */
    public SmsSendContext setTemplateContent(String templateContent) {
        this.templateContent = templateContent;
        return this;
    }

    /**
     * 获取短信记录。
     *
     * @return 处理结果
     */
    public SmsRecord getSmsRecord() {
        return smsRecord;
    }

    /**
     * 设置短信记录。
     *
     * @param smsRecord 短信记录参数
     * @return 处理结果
     */
    public SmsSendContext setSmsRecord(SmsRecord smsRecord) {
        this.smsRecord = smsRecord;
        return this;
    }
}
