package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.config.ConfigService;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTransport;
import org.springframework.beans.factory.DisposableBean;

/**
 * 按目标namespace隔离专属Nacos客户端，不绑定Center自身消费。
 *
 * @author zhouxinlei
 * @see OssPublicationTransport
 * @since 2026-10-07
 */
public final class NacosOssPublicationRouter implements OssPublicationTransport, DisposableBean {

    private final Properties base;

    private final Map<String, ConfigService> clients = new HashMap<>();

    /**
     * 按受控命名空间建立独立Nacos客户端路由。
     *
     * @param base 部署侧Nacos基础连接属性
     */
    public NacosOssPublicationRouter(Properties base) {
        this.base = new Properties();
        this.base.putAll(base);
    }

    private synchronized ConfigService client(String namespace) throws Exception {
        ConfigService existing = clients.get(namespace);
        if (existing != null) {
            return existing;
        }
        Properties properties = new Properties();
        properties.putAll(base);
        properties.setProperty(PropertyKeyConst.NAMESPACE, namespace);
        ConfigService next = NacosFactory.createConfigService(properties);
        clients.put(namespace, next);
        return next;
    }

    /**
     * 读取指定发布目标的当前内容与CAS摘要。
     *
     * @param target 受控发布目标及范围
     * @return 当前发布内容及Nacos CAS摘要
     */
    public String read(OssPublicationTargetDefinition target) throws Exception {
        return client(target.getNamespaceId())
                .getConfig(target.getDataId(), target.getGroupName(), 5000);
    }

    /**
     * 按远端摘要执行受控目标内容的CAS发布。
     *
     * @param target  受控发布目标及范围
     * @param payload 不含明文凭据的OSS快照内容
     * @param md5     Nacos当前内容的MD5摘要，用于CAS条件匹配
     * @return CAS条件匹配且发布成功时返回true
     */
    public boolean compareAndSet(OssPublicationTargetDefinition target, String payload, String md5)
            throws Exception {
        if (md5 == null || !md5.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("首次创建须独立授权");
        }
        return client(target.getNamespaceId())
                .publishConfigCas(target.getDataId(), target.getGroupName(), payload, md5);
    }

    /**
     * 远端文档缺失时的受控首次创建；远端已有任何内容时失败关闭。
     *
     * @param target  受控发布目标及范围
     * @param payload 不含明文凭据的OSS快照内容
     */
    @Override
    public void bootstrap(OssPublicationTargetDefinition target, String payload) throws Exception {
        String existing = read(target);
        if (existing != null && !existing.trim().isEmpty()) {
            throw new IllegalStateException("远端已存在发布文档，仅允许初始化空目标");
        }
        boolean published =
                client(target.getNamespaceId())
                        .publishConfig(target.getDataId(), target.getGroupName(), payload);
        if (!published) {
            throw new IllegalStateException("远端初始化发布失败");
        }
    }

    /**
     * 关闭并释放已创建的Nacos客户端。
     */
    public synchronized void destroy() throws Exception {
        Exception failure = null;
        for (ConfigService client : clients.values()) {
            try {
                client.shutDown();
            } catch (Exception e) {
                failure = e;
            }
        }
        clients.clear();
        if (failure != null) {
            throw new IllegalStateException("OSS发布客户端关闭失败");
        }
    }
}
