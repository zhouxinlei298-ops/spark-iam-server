package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import com.github.sparkzxl.oss.attachment.AttachmentIdentity;
import com.github.sparkzxl.oss.attachment.AttachmentIdentityProvider;
import com.github.sparkzxl.oss.attachment.AttachmentSigner;
import com.github.sparkzxl.oss.attachment.SignedAttachment;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 附件地址刷新宿主适配：从管理面可信上下文提取身份，查表签发委托附件应用服务。
 *
 * <p>解析器与响应刷新增强由 {@code sparkzxl-oss-starter} 自动装配；宿主只提供
 * 身份提取与归属校验后的短期地址签发。
 *
 * @author zhouxinlei
 * @since 2026-10-25
 */
@Configuration(proxyBeanMethods = false)
public class OssAttachmentSpiConfiguration {

    /**
     * 传输方式策略解析器：直连/中继两套实现，按发布目标的传输方式选择。
     *
     * <p>对外 URL 的浏览器前缀取自部署配置 {@code spark.iam.deployment.browser-api-prefix}：
     * 该前缀属于部署侧反代契约（例如 {@code /api}），后端只拼接、不硬编码；默认空表示
     * 直连后端形态。</p>
     *
     * @param deploymentProperties 部署级地址契约配置
     * @return 传输方式策略解析器
     */
    @Bean
    public com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer
            .OssTransferGateways ossTransferGateways(
                    com.github.sparkzxl.oauth.administration.shared.infrastructure.config
                            .ApolloDeploymentProperties deploymentProperties) {
        return new com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer
                .OssTransferGateways(deploymentProperties.getBrowserApiPrefix());
    }

    /**
     * 从管理面可信上下文读取当前身份。
     *
     * @return 当前身份；协议端点或后台线程无上下文时返回 null
     */
    @Bean
    public AttachmentIdentityProvider ossAttachmentIdentityProvider(AuthenticatedUserContext context) {
        return () -> {
            try {
                return new AttachmentIdentity(context.requiredTenantId(), context.requiredSubject());
            } catch (RuntimeException e) {
                return null;
            }
        };
    }

    /**
     * 查表签发：归属、租户与主体校验全部由附件应用服务承担。
     *
     * @param fileOperateService 附件应用服务契约
     * @return 附件签发适配
     */
    @Bean
    public AttachmentSigner ossAttachmentSigner(FileOperateService fileOperateService) {
        return (tenantId, ownerSubjectId, attachmentId) -> {
            OssAttachmentAccessVO access = fileOperateService.accessUrl(attachmentId);
            return new SignedAttachment(access.getUrl(), access.getExpiresAt());
        };
    }
}
