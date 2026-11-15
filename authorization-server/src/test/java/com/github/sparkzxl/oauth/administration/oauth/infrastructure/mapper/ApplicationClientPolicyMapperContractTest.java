package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import java.lang.reflect.Method;
import java.util.Arrays;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 客户端策略协议读取列的契约测试。
 *
 * <p>协议路径使用显式列清单；实体新增字段后若忘记同步该清单，会出现"落库成功但运行时读到 null"
 * 的静默故障。这里把清单固定下来，新增策略列时必须同步更新。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-13
 */
class ApplicationClientPolicyMapperContractTest {

    @Test
    void protocolSelectCarriesEveryAcrPolicyColumn() throws NoSuchMethodException {
        Method method = ApplicationClientPolicyMapper.class
                .getMethod("getByAppIdForProtocol", String.class);
        Select select = method.getAnnotation(Select.class);

        assertTrue(select != null, "协议读取必须声明显式列清单");
        String sql = String.join(" ", Arrays.asList(select.value()));

        assertTrue(sql.contains("default_acr_values"),
                "协议列清单缺少 default_acr_values: " + sql);
        assertTrue(sql.contains("minimum_acr_value"),
                "协议列清单缺少 minimum_acr_value: " + sql);
        assertTrue(sql.contains("acr_loa_map"),
                "协议列清单缺少 acr_loa_map: " + sql);
    }
}
