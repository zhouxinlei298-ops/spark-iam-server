package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.log.annotation.OptLogRecord;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueDTO;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端密钥签发/轮换/吊销接口不挂请求日志与操作审计（2026-12-25 裁决：轮换等操作不再记录）：
 * generate / rotate 的返回值是刚签发的一次性明文，移除注解后请求日志与操作审计均不落任何密钥相关内容；
 * 入参里也没有密钥字段，双重保证明文与操作痕迹不进入日志与审计面。
 */
class ApplicationClientSecretControllerRequestLogTest {

    @Test
    void issuingRotatingAndRevokingCarryNoRequestLogOrOperationAudit() {
        for (String operation : Arrays.asList("generate", "rotate", "revoke")) {
            HttpRequestLog requestLog = findRequestLog(operation);
            assertThat(requestLog).as(operation + " 已移除请求日志注解").isNull();
        }
        // 操作审计（sys_operate_log）：三个操作均不再标注 @OptLogRecord。
        for (String operation : Arrays.asList("generate", "rotate", "revoke")) {
            Method method = findMethod(operation);
            assertThat(method).as(operation).isNotNull();
            assertThat(method.isAnnotationPresent(OptLogRecord.class))
                    .as(operation + " 已移除操作审计注解").isFalse();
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

    private Method findMethod(String operation) {
        for (Method method : ApplicationClientSecretController.class.getDeclaredMethods()) {
            if (method.getName().equals(operation)) {
                return method;
            }
        }
        return null;
    }
}
