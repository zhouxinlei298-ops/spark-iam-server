package com.github.sparkzxl.oauth.sharedkernel.common;

import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

/**
 * <p>
 * 手机号校验工具
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-07 11:28:23
 */
public class PhoneNumberUtil {

    private static final Pattern MAINLAND_MOBILE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private PhoneNumberUtil() {
    }

    /**
     * 判断Valid手机号。
     *
     * @param mobile 手机号参数
     * @return 是否成功
     */
    public static boolean isValidMobile(String mobile) {
        return StringUtils.isNotBlank(mobile) && MAINLAND_MOBILE_PATTERN.matcher(mobile.trim()).matches();
    }
}
