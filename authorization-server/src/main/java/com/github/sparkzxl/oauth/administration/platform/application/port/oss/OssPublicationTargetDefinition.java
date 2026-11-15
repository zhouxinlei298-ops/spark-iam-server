package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import lombok.Getter;

/**
 * 从可信部署配置读取的发布目标，浏览器请求不能指定命名空间或分组。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
@Getter
public final class OssPublicationTargetDefinition {

    public static final String DATA_ID = "spark-oss-config.yaml";

    private final String namespaceId;

    private final String groupName;

    private final String environment;

    private final String dataId;

    private OssPublicationScope scope;

    private String name;

    /**
     * 固定当前环境的唯一发布目标。
     *
     * @param namespaceId Nacos命名空间ID，空串表示public
     * @param groupName   Nacos分组
     * @param environment 环境编码，用于消费端匹配
     */
    public OssPublicationTargetDefinition(
            String namespaceId, String groupName, String environment) {
        this(namespaceId, groupName, DATA_ID, environment);
    }

    /**
     * 固定Nacos发布位置与部署环境。
     *
     * @param namespaceId 受控Nacos命名空间
     * @param groupName   受控Nacos配置分组
     * @param dataId      受控Nacos配置文档标识
     * @param environment 部署环境标识
     */
    public OssPublicationTargetDefinition(
            String namespaceId, String groupName, String dataId, String environment) {
        if (dataId == null || !dataId.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) {
            throw new IllegalArgumentException("OSS DataId非法");
        }
        this.dataId = dataId;
        if (namespaceId == null
                || groupName == null
                || groupName.trim().isEmpty()
                || environment == null
                || environment.trim().isEmpty()) {
            throw new IllegalArgumentException("OSS发布环境和目标未配置");
        }
        this.namespaceId = namespaceId;
        this.groupName = groupName;
        this.environment = environment;
    }

    /**
     * 每次管理事务使用已锁定目标的完整定义，返回独立不可变范围。
     *
     * @param scope 已锁定目标的服务身份、租户授权及配置挂载
     * @return 包含已锁定授权范围的独立目标定义
     */
    public OssPublicationTargetDefinition withScope(OssPublicationScope scope) {
        if (scope == null) {
            throw new IllegalArgumentException("发布范围不能为空");
        }
        OssPublicationTargetDefinition result =
                new OssPublicationTargetDefinition(namespaceId, groupName, dataId, environment);
        result.scope = scope;
        result.name = name;
        return result;
    }

    /**
     * 复用读取到的展示名称，不为名称另查数据库。
     *
     * @param name 名称参数
     * @return 处理结果
     */
    public OssPublicationTargetDefinition withName(String name) {
        OssPublicationTargetDefinition result = new OssPublicationTargetDefinition(namespaceId, groupName, dataId, environment);
        result.scope = scope;
        result.name = name;
        return result;
    }

}
