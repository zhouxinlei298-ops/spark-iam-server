package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import java.lang.reflect.Method;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应用客户端Mapper测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApplicationClientMapperTest {

    @Test
    void globalAppIdLookupBypassesImplicitRequestTenant() throws NoSuchMethodException {
        Method method = ApplicationClientMapper.class.getMethod("getByAppId", String.class);

        assertNotNull(method.getAnnotation(InterceptorIgnore.class));
        Select select = method.getAnnotation(Select.class);
        assertNotNull(select);
        assertTrue(select.value()[0].contains("is_delete = 0 AND app_id = #{appId}"));
    }
}
