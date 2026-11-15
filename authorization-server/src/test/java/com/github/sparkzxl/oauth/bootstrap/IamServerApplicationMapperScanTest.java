package com.github.sparkzxl.oauth.bootstrap;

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
class IamServerApplicationMapperScanTest {

    @Test
    void scansAdministrationInfrastructureMappersExplicitly() {
        MapperScan mapperScan = IamServerApplication.class.getAnnotation(MapperScan.class);

        assertEquals(Mapper.class, mapperScan.annotationClass());
        assertArrayEquals(new String[]{"com.github.sparkzxl.oauth.administration", "com.github.sparkzxl.oauth.iam"},
                mapperScan.basePackages());
    }

}
