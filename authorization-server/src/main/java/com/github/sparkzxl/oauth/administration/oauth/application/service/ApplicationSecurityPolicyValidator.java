package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.math.BigInteger;
import java.net.InetAddress;
import java.util.Collections;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;

/**
 * 应用安全策略校验器。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
final class ApplicationSecurityPolicyValidator {

    private static final int MAX_ATTEMPTS_LIMIT = 100;
    private static final int MAX_LOCK_DURATION_SECONDS = 86400;

    private final ObjectMapper objectMapper;

    ApplicationSecurityPolicyValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    void validate(ApplicationSecurityPolicy policy) {
        ArgumentAssert.notNull(policy, "应用安全策略不能为空");
        ArgumentAssert.notBlank(policy.getAppId(), "应用ID不能为空");
        validateMaxAttempts(policy.getClientAuthMaxAttempts(), "客户端认证最大失败次数");
        validateMaxAttempts(policy.getCredentialAuthMaxAttempts(), "资源拥有者凭据认证最大失败次数");
        ArgumentAssert.notNull(policy.getAttemptWindowSeconds(), "认证失败统计窗口不能为空");
        ArgumentAssert.isTrue(policy.getAttemptWindowSeconds() > 0
                        && policy.getAttemptWindowSeconds() <= MAX_LOCK_DURATION_SECONDS,
                "认证失败统计窗口必须在1到86400秒之间");
        ArgumentAssert.notNull(policy.getLockDurationSeconds(), "锁定时长不能为空");
        ArgumentAssert.isTrue(policy.getLockDurationSeconds() > 0
                        && policy.getLockDurationSeconds() <= MAX_LOCK_DURATION_SECONDS,
                "锁定时长必须在1到86400秒之间");
        parseCidrs(policy.getIpAllowlist(), "IP白名单");
        parseCidrs(policy.getIpBlocklist(), "IP黑名单");
    }

    List<String> parseCidrs(String value, String fieldName) {
        if (StringUtils.isBlank(value)) {
            return Collections.emptyList();
        }
        try {
            List<String> cidrs = objectMapper.readValue(value, new TypeReference<List<String>>() {
            });
            ArgumentAssert.notNull(cidrs, fieldName + "必须是CIDR JSON数组");
            ArgumentAssert.isTrue(cidrs.size() <= 100, fieldName + "最多支持100条CIDR");
            for (String cidr : cidrs) {
                validateCidr(cidr, fieldName);
            }
            return cidrs;
        } catch (Exception exception) {
            if (exception instanceof com.github.sparkzxl.core.support.ArgumentException) {
                throw (com.github.sparkzxl.core.support.ArgumentException) exception;
            }
            throw new com.github.sparkzxl.core.support.ArgumentException(fieldName + "必须是CIDR JSON数组");
        }
    }

    private void validateCidr(String cidr, String fieldName) throws Exception {
        ArgumentAssert.notBlank(cidr, fieldName + "包含空CIDR");
        String[] parts = cidr.split("/", 2);
        ArgumentAssert.isTrue(parts.length == 2 && StringUtils.isNotBlank(parts[0]) && StringUtils.isNotBlank(parts[1]),
                fieldName + "必须使用CIDR格式");
        InetAddress address = InetAddress.getByName(parts[0]);
        ArgumentAssert.isTrue(parts[0].equals(address.getHostAddress()), fieldName + "包含非规范IP地址");
        int prefix = Integer.parseInt(parts[1]);
        int bitLength = address.getAddress().length * Byte.SIZE;
        ArgumentAssert.isTrue(prefix >= 0 && prefix <= bitLength, fieldName + "CIDR前缀长度不正确");
        BigInteger value = new BigInteger(1, address.getAddress());
        int hostBits = bitLength - prefix;
        if (hostBits > 0) {
            BigInteger hostMask = BigInteger.ONE.shiftLeft(hostBits).subtract(BigInteger.ONE);
            ArgumentAssert.isTrue(value.and(hostMask).equals(BigInteger.ZERO), fieldName + "必须使用网络地址");
        }
    }

    private void validateMaxAttempts(Integer maxAttempts, String fieldName) {
        ArgumentAssert.notNull(maxAttempts, fieldName + "不能为空");
        ArgumentAssert.isTrue(maxAttempts > 0 && maxAttempts <= MAX_ATTEMPTS_LIMIT,
                fieldName + "必须在1到100之间");
    }
}
