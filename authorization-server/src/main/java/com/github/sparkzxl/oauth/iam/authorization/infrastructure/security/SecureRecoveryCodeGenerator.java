package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.authorization.application.port.RecoveryCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 使用 {@link SecureRandom} 生成恢复码。
 * </p>
 * <p>
 * 每个恢复码由三组五位 Base32 字符组成，共 75 bit 熵；字符集排除易混淆字符，便于人工抄写。
 * 同一批次内保证不重复。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SecureRecoveryCodeGenerator implements RecoveryCodeGenerator {

    /**
     * 单批恢复码数量。
     */
    private static final int BATCH_SIZE = 10;
    /**
     * 每个恢复码的分组数。
     */
    private static final int GROUP_COUNT = 3;
    /**
     * 每个分组的字符数。
     */
    private static final int GROUP_LENGTH = 5;
    /**
     * 去除 0/O/1/I/L 等易混淆字符的 Base32 字符集。
     */
    private static final char[] ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();

    private final SecureRandom random = new SecureRandom();

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> generate() {
        Set<String> codes = new LinkedHashSet<>();
        while (codes.size() < BATCH_SIZE) {
            codes.add(nextCode());
        }
        return new ArrayList<>(codes);
    }

    private String nextCode() {
        StringBuilder code = new StringBuilder(GROUP_COUNT * GROUP_LENGTH + GROUP_COUNT - 1);
        for (int group = 0; group < GROUP_COUNT; group++) {
            if (group > 0) {
                code.append('-');
            }
            for (int index = 0; index < GROUP_LENGTH; index++) {
                code.append(ALPHABET[random.nextInt(ALPHABET.length)]);
            }
        }
        return code.toString();
    }
}
