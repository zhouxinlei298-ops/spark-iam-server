package com.github.sparkzxl.oauth.architecture;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code @HttpRequestLog} 敏感字段无明文门禁（A-14，2026-11-05）。
 *
 * <p>被 {@code @HttpRequestLog} 记录入参且含明文密码的 DTO，其敏感字段必须
 * {@code @JsonProperty(WRITE_ONLY)}——请求体反序列化可绑定，但 Jackson 序列化
 * （{@code HttpRequestLogInterceptor} 写日志的通道）不输出明文。本测试对每个
 * DTO 以真实 Jackson 写出并断言密文值不出现；新增被日志记录的敏感 DTO 必须登记
 * 到 {@link #LOGGED_SENSITIVE_DTOS} 并具备 WRITE_ONLY。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class HttpRequestLogSensitiveFieldTest {

    private static final String SECRET = "Plaintext-Password-#2026";

    /**
     * 被 @HttpRequestLog 记录且含明文敏感字段的 DTO（A-14 扫描结论，2026-11-05）。
     */
    private static final List<Class<?>> LOGGED_SENSITIVE_DTOS = Arrays.asList(
            com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigSaveDTO.class,
            com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigUpdateDTO.class,
            com.github.sparkzxl.oauth.administration.principal.application.model.ForgotPasswordDTO.class,
            com.github.sparkzxl.oauth.administration.principal.application.model.UserResetPasswordDTO.class,
            com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO.class,
            com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO.class,
            com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO.class);

    @Test
    void loggedSensitiveFieldsAreWriteOnlyAndNeverSerialized() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        for (Class<?> dto : LOGGED_SENSITIVE_DTOS) {
            Object instance = dto.getDeclaredConstructor().newInstance();
            Method setter = Arrays.stream(dto.getMethods())
                    .filter(m -> m.getName().equals("setPassword"))
                    .findFirst().orElseThrow(() ->
                            new AssertionError(dto.getName() + " 缺少 setPassword，请核对字段名"));
            setter.invoke(instance, SECRET);
            String json = mapper.writeValueAsString(instance);
            assertFalse(json.contains(SECRET),
                    dto.getSimpleName() + " 的明文 password 不得出现在 @HttpRequestLog 序列化输出");
        }
    }

    @Test
    void writeOnlyStillBindsRequestBodies() throws Exception {
        // WRITE_ONLY 只抑制序列化，不抑制反序列化（请求体绑定不受影响）
        ObjectMapper mapper = new ObjectMapper();
        com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO dto =
                mapper.readValue("{\"username\":\"alice\",\"password\":\"" + SECRET + "\"}",
                        com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO.class);
        assertEquals(SECRET, dto.getPassword());
    }
}
