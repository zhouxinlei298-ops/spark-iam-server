package org.apollo.oauth.bootstrap;

import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitScan;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 用户Center应用MapperScan测试。
 *
 * @author zhouxinlei
 * @since 2026-07-22
 */
class UserCenterApplicationMapperScanTest {

    @Test
    void scansAdministrationInfrastructureMappersExplicitly() {
        MapperScan mapperScan = UserCenterApplication.class.getAnnotation(MapperScan.class);

        assertEquals(Mapper.class, mapperScan.annotationClass());
        assertArrayEquals(new String[]{"org.apollo.oauth.administration", "org.apollo.oauth.iam"},
                mapperScan.basePackages());
    }

    @Test
    void scansAdministrationInfrastructureRetrofitClientsExplicitly() {
        RetrofitScan retrofitScan = UserCenterApplication.class.getAnnotation(RetrofitScan.class);

        assertArrayEquals(new String[]{
                "org.apollo.open.docking.client",
                "org.apollo.oauth.administration.shared.infrastructure.client"
        }, retrofitScan.basePackages());
    }
}
