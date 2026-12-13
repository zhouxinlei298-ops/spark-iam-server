package com.github.sparkzxl.oauth.administration.platform.interfaces;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPartRelayRejectException;
import com.github.sparkzxl.oauth.bootstrap.support.advice.OssUploadExceptionAdvice;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 附件上传 advice 只保留路由专属异常契约。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class OssUploadExceptionAdviceContractTest {

    @Test
    void onlyRouteSpecificUploadAndPermissionErrorsAreHandled() {
        List<Class<?>> handledTypes = Arrays.stream(
                        OssUploadExceptionAdvice.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(ExceptionHandler.class))
                .flatMap(method ->
                        Arrays.stream(method.getAnnotation(ExceptionHandler.class).value()))
                .collect(Collectors.toList());
        assertThat(handledTypes)
                .containsExactlyInAnyOrder(
                        SecurityException.class,
                        OssPartRelayRejectException.class,
                        MaxUploadSizeExceededException.class,
                        MultipartException.class);
    }
}
