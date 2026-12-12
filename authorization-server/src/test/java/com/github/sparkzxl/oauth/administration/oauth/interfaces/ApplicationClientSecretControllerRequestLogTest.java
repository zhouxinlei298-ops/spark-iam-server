package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueDTO;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端密钥签发与吊销接口的请求日志不得携带密钥明文（与 R-03、附件下载端点同源）：
 * 出参不记录——generate / rotate 的返回值是刚签发的一次性明文；会被记录的入参里也没有密钥字段。
 */
class ApplicationClientSecretControllerRequestLogTest {

    @Test
    void issuingAndRevokingKeepTheRequestLogButNeverRecordTheResponse() {
        for (String operation : Arrays.asList("generate", "rotate", "revoke")) {
            HttpRequestLog requestLog = findRequestLog(operation);
            assertThat(requestLog).as(operation + " 保留请求日志以留审计痕迹").isNotNull();
            assertThat(requestLog.response())
                    .as(operation + " 的返回值含一次性明文，不得写入请求日志")
                    .isFalse();
        }
    }

    @Test
    void theIssuingRequestCarriesNoSecretField() {
        // 入参默认会被请求日志记录：签发请求体里不能出现任何密钥字段。
        assertThat(Arrays.stream(ApplicationClientSecretIssueDTO.class.getDeclaredFields()).map(Field::getName))
                .noneMatch(name -> name.toLowerCase().contains("secret"));
    }

    private HttpRequestLog findRequestLog(String operation) {
        for (Method method : ApplicationClientSecretController.class.getDeclaredMethods()) {
            if (method.getName().equals(operation) && method.isAnnotationPresent(HttpRequestLog.class)) {
                return method.getAnnotation(HttpRequestLog.class);
            }
        }
        return null;
    }
}
