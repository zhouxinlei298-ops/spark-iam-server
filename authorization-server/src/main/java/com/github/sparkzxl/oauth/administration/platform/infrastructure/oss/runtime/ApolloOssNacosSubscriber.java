package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime;

import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentialException;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

/**
 * 业务侧唯一DataId的监听生命周期，首次未发布时保留监听并等待管理面发布。
 * 无有效快照期间运行时拒绝文件操作；已存在但无效的配置仍拒绝启动。
 *
 * @author zhouxinlei
 * @version 1.0
 * @see InitializingBean
 * @since 2026-10-06 20:12:51
 */
@Slf4j
public final class ApolloOssNacosSubscriber implements InitializingBean, DisposableBean {

    public static final String DATA_ID = OssPublicationTargetDefinition.DATA_ID;

    private final ConfigService client;

    private final String group;

    private final String dataId;

    private final OssPublishedRuntime runtime;

    private final Listener listener;

    /**
     * 绑定可信Nacos订阅位置与运行时；启动时加载有效快照。
     *
     * @param client  绑定命名空间的Nacos客户端
     * @param group   受控Nacos配置分组
     * @param runtime 接收有效快照的OSS运行时
     */
    public ApolloOssNacosSubscriber(
            ConfigService client, String group, OssPublishedRuntime runtime) {
        this(client, group, DATA_ID, runtime);
    }

    /**
     * 绑定可信Nacos订阅位置与运行时；启动时加载有效快照。
     *
     * @param client  绑定命名空间的Nacos客户端
     * @param group   受控Nacos配置分组
     * @param dataId  受控Nacos配置文档标识
     * @param runtime 接收有效快照的OSS运行时
     */
    public ApolloOssNacosSubscriber(
            ConfigService client, String group, String dataId, OssPublishedRuntime runtime) {
        if (dataId == null || !dataId.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) {
            throw new IllegalArgumentException("OSS订阅DataId非法");
        }
        this.dataId = dataId;
        this.client = client;
        this.group = group;
        this.runtime = runtime;
        this.listener =
                new Listener() {

                    /** {@inheritDoc} */
                    @Override
                    public Executor getExecutor() {
                        return null;
                    }

                    /** {@inheritDoc} */
                    @Override
                    public void receiveConfigInfo(String document) {
                        try {
                            runtime.accept(document);
                        } catch (RuntimeException exception) {
                            // 保留最后有效代际；com.github.sparkzxl.oss到期后拒绝新操作，不输出配置或外部异常正文。
                            log.warn("OSS发布配置拒绝生效，错误类型={}", exception.getClass().getSimpleName());
                        }
                    }
                };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void afterPropertiesSet() throws Exception {
        try {
            String initial = client.getConfigAndSignListener(dataId, group, 5000, listener);
            if (initial == null || initial.trim().isEmpty()) {
                log.warn("OSS首次发布文档缺失，等待管理面完成首次发布；无有效快照期间文件操作不可用");
                return;
            }
            runtime.accept(initial);
        } catch (Exception exception) {
            if (exception instanceof OssCredentialException) {
                log.error("OSS首次发布配置不可用，错误码={}",
                        ((OssCredentialException) exception).getErrorCode().getCode());
            } else {
                log.error("OSS首次发布配置不可用，错误类型={}",
                        exception.getClass().getSimpleName());
            }
            client.removeListener(dataId, group, listener);
            throw new IllegalStateException("OSS首次发布配置不可用");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void destroy() {
        client.removeListener(dataId, group, listener);
    }
}
