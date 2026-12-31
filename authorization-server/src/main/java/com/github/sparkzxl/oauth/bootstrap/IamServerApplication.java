package com.github.sparkzxl.oauth.bootstrap;

import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 用户Center应用。
 *
 * @author zhouxinlei
 * @since 2023-04-05 10:54:16
 */
@Import(SecurityKeyringConfiguration.class)
@SpringBootApplication(scanBasePackages = {"com.github.sparkzxl.oauth"})
@MapperScan(basePackages = {"com.github.sparkzxl.oauth.administration",
        "com.github.sparkzxl.oauth.iam"}, annotationClass = Mapper.class)
@EnableScheduling
@EnableDiscoveryClient
@EnableAsync(proxyTargetClass = true)
public class IamServerApplication {

    /**
     * 启动应用。
     *
     * @param args 启动参数，透传给 Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(IamServerApplication.class, args);
    }
}
