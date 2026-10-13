package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;

/**
 * 组织动态属性历史值分类器。
 *
 * <p>ADP envelope 以格式前缀识别；PLAINTEXT 只接受与登记字段匹配的可验证明文格式；
 * UCSDB 依赖显式受控来源并由历史解密结果验证。所有无法确认来源或格式的值均返回 UNKNOWN，
 * 调用方必须隔离，不得按明文重加密，也不得把敏感值写入日志或隔离记录。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class OrganizationAttributeLegacyValueResolver {

    /**
     * 类型。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public enum Kind {CURRENT_ADP, PLAINTEXT, UCSDB, UNKNOWN}

    private static final String ADP_PREFIX = "adp:v1:";
    private static final String UCSDB_SOURCE = "UCSDB";
    private static final Pattern MOBILE = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern ID_NUMBER = Pattern.compile("\\d{17}[0-9Xx]");
    private static final Pattern NUMBER = Pattern.compile("\\d{6,32}");

    private OrganizationAttributeLegacyValueResolver() {
    }

    /**
     * 按字段格式、envelope、掩码特征和受控历史来源分类，不返回或记录历史值本身。
     *
     * @param protectionFieldCode 保护字段编码，用于识别组织动态字段格式
     * @param value               历史业务值
     * @param source              迁移任务声明的受控历史来源
     * @return 来源分类；UNKNOWN 表示必须隔离
     */
    public static Kind classify(String protectionFieldCode, String value, String source) {
        if (StringUtils.startsWith(value, ADP_PREFIX)) {
            return Kind.CURRENT_ADP;
        }
        if (StringUtils.isBlank(value) || StringUtils.contains(value, '*')) {
            return Kind.UNKNOWN;
        }
        if (UCSDB_SOURCE.equals(source)) {
            return Kind.UCSDB;
        }
        return isKnownPlaintext(protectionFieldCode, value) ? Kind.PLAINTEXT : Kind.UNKNOWN;
    }

    private static boolean isKnownPlaintext(String protectionFieldCode, String value) {
        if (ProtectedFieldCode.ORGANIZATION_CONTACT_PHONE.equals(protectionFieldCode)) {
            return MOBILE.matcher(value).matches();
        }
        if (ProtectedFieldCode.ORGANIZATION_ID_NUMBER.equals(protectionFieldCode)) {
            return ID_NUMBER.matcher(value).matches();
        }
        if (ProtectedFieldCode.ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER.equals(protectionFieldCode)
                || ProtectedFieldCode.ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER.equals(protectionFieldCode)) {
            return NUMBER.matcher(value).matches();
        }
        return false;
    }
}
