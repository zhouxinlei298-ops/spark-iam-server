package org.apollo.oauth.bootstrap;

import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitScan;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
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
@SpringBootApplication(scanBasePackages = {"org.apollo.oauth"})
@MapperScan(basePackages = {"org.apollo.oauth.administration", "org.apollo.oauth.iam"}, annotationClass = Mapper.class)
@RetrofitScan(basePackages = {
        "org.apollo.open.docking.client",
        "org.apollo.oauth.administration.shared.infrastructure.client"
})
@EnableScheduling
@EnableDiscoveryClient
@EnableAsync(proxyTargetClass = true)
public class UserCenterApplication {

    /**
     * 启动应用。
     *
     * @param args args参数
     */
    public static void main(String[] args) {
        SpringApplication.run(UserCenterApplication.class, args);
    }
}
