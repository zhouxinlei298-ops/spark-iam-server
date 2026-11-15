package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

/**
 * 外部配置发布端口，网络操作只能在管理事务提交后执行。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public interface OssPublicationTransport {

    /**
     * 读取完整远端文档；不存在返回null。
     *
     * @param target 受控目标的环境与Nacos定位信息
     * @return 完整远端文档，不存在时返回null
     */
    String read(OssPublicationTargetDefinition target) throws Exception;

    /**
     * 按已读取文档的MD5执行CAS，不允许无条件覆盖。
     *
     * @param target      受控目标的环境与Nacos定位信息
     * @param payload     不含明文凭据的OSS快照内容
     * @param expectedMd5 Nacos当前内容的CAS摘要
     * @return CAS条件匹配且发布成功时返回true
     */
    boolean compareAndSet(OssPublicationTargetDefinition target, String payload, String expectedMd5)
            throws Exception;

    /**
     * 远端文档缺失时的受控首次创建；远端已存在任何内容时必须失败关闭。
     *
     * @param target  受控目标的环境与Nacos定位信息
     * @param payload 不含明文凭据的OSS快照内容
     */
    void bootstrap(OssPublicationTargetDefinition target, String payload) throws Exception;
}
