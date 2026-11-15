package com.github.sparkzxl.oauth.architecture;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R-03 回归守卫（2026-11-05）：社交供应商 secret 写入端点不得开启请求日志。
 *
 * <p>{@code POST /admin/social-provider-config/{id}/secret} 的入参含明文
 * {@code clientSecret}——端点必须保持无 {@code @HttpRequestLog}，且 DTO 的
 * {@code toString()} 已排除该字段（双重防线）。有人在密钥端点上补日志注解时，
 * 本测试失败并要求先做脱敏评估。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class SocialProviderSecretLoggingGuardTest {

    @Test
    void secretWriteEndpointMustNotBeRequestLogged() throws ClassNotFoundException {
        Class<?> controller = Class.forName(
                "com.github.sparkzxl.oauth.administration.principal.interfaces.SocialProviderConfigController");
        Method secret = Arrays.stream(controller.getDeclaredMethods())
                .filter(m -> m.getName().equals("writeSocialProviderConfigSecret"))
                .findFirst().orElseThrow(() ->
                        new AssertionError("writeSocialProviderConfigSecret 方法必须存在（防扫描对象漂移）"));
        assertFalse(AnnotationUtils.findAnnotation(secret,
                        com.github.sparkzxl.log.annotation.HttpRequestLog.class) != null,
                "secret 写入端点不得添加 @HttpRequestLog（明文密钥不入日志，R-03）");
    }

    @Test
    void secretDtoToStringMustExcludeClientSecret() throws Exception {
        // Lombok 注解是 SOURCE 保留（运行期反射不可见）——直接断言行为：toString 不携带明文
        Class<?> dto = Class.forName(
                "com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigSecretWriteDTO");
        Object instance = dto.getDeclaredConstructor().newInstance();
        dto.getMethod("setClientSecret", String.class).invoke(instance, "Plaintext-Secret-#2026");
        String text = instance.toString();
        assertFalse(text.contains("Plaintext-Secret-#2026"),
                "secret DTO 的 toString 必须排除 clientSecret（R-03 双重防线）: " + text);
    }
}
