package org.apollo.oauth.administration.platform.infrastructure.oss.publication;

import com.alibaba.nacos.api.config.ConfigService;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTransport;

/**
 * 使用专属命名空间客户端执行业务DataId的CAS发布，不管理客户端生命周期。
 *
 * @author zhouxinlei
 * @see OssPublicationTransport
 * @since 2026-10-06
 */
public final class NacosOssPublicationTransport implements OssPublicationTransport {

    private final ConfigService client;

    private final String namespaceId;

    /**
     * 绑定Nacos客户端及其可信命名空间。
     *
     * @param client      绑定命名空间的Nacos客户端
     * @param namespaceId 受控Nacos命名空间
     */
    public NacosOssPublicationTransport(ConfigService client, String namespaceId) {
        this.client = client;
        this.namespaceId = namespaceId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String read(OssPublicationTargetDefinition target) throws Exception {
        assertNamespace(target);
        return client.getConfig(target.getDataId(), target.getGroupName(), 5000);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean compareAndSet(
            OssPublicationTargetDefinition target, String payload, String expectedMd5)
            throws Exception {
        assertNamespace(target);
        if (expectedMd5 == null || !expectedMd5.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("首次创建必须由独立受控初始化完成");
        }
        return client.publishConfigCas(
                target.getDataId(), target.getGroupName(), payload, expectedMd5);
    }

    private void assertNamespace(OssPublicationTargetDefinition target) {
        if (!namespaceId.equals(target.getNamespaceId())) {
            throw new IllegalArgumentException("发布客户端命名空间不匹配");
        }
    }
}
