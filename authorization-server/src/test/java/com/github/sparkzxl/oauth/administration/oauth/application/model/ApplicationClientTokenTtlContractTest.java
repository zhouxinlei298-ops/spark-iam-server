package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.util.Arrays;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 应用客户端令牌TTLContract测试。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
class ApplicationClientTokenTtlContractTest {

    private static final List<String> LEGACY_TTL_FIELDS = Arrays.asList(
            "codeExpiresIn", "idTokenExpiresIn", "accessTokenExpiresIn", "refreshTokenExpiresIn");

    @Test
    void adminClientContractsDoNotExposeLegacyTokenTtlColumns() {
        Arrays.asList(ApplicationClientDTO.class, ApplicationClientSaveDTO.class,
                        ApplicationClientUpdateDTO.class, ApplicationClientVO.class, ApplicationClient.class)
                .forEach(type -> assertThat(declaredFieldNames(type))
                        .doesNotContainAnyElementsOf(LEGACY_TTL_FIELDS));
    }

    private List<String> declaredFieldNames(Class<?> type) {
        return Arrays.stream(type.getDeclaredFields())
                .map(java.lang.reflect.Field::getName)
                .collect(java.util.stream.Collectors.toList());
    }
}
