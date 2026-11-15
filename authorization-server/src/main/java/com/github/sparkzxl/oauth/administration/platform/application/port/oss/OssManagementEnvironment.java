package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand;

/**
 * 可信部署目标与本地SecretStore端口；浏览器不能指定文件路径和发布目标。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public interface OssManagementEnvironment {

    /**
     * 读取当前环境的受控发布目标。
     *
     * @return 当前环境的受控发布目标
     */
    OssPublicationTargetDefinition target();

    /**
     * 验证发布目标属于当前允许的环境与服务。
     *
     * @param command 应用层管理命令
     */
    void validateTarget(OssPublicationTargetCommand command);

    /**
     * 读取管理面允许选择的环境和目标选项。
     *
     * @return 当前环境允许选择的服务、DataId和租户范围选项
     */
    OssPublicationTargetOptions targetOptions();

    /**
     * 受控初始化缺失的远端首次文档；远端已有内容时失败关闭。
     *
     * @param target  受控发布目标
     * @param payload 不含明文凭据的OSS快照内容
     */
    void bootstrapTarget(OssPublicationTargetDefinition target, String payload);

    /**
     * 将数据平面凭据保存为受保护引用。
     *
     * @param secretKey 待保护保存的数据平面秘密，仅作为瞬时输入
     * @param accessKey 待保护保存的数据平面访问标识，仅作为瞬时输入
     * @return 不包含明文凭据的受保护引用
     */
    String saveCredentials(String accessKey, String secretKey);

    /**
     * 验证数据平面秘密引用符合保护策略。
     *
     * @param reference 待校验的数据平面凭据保护引用
     */
    void validateReference(String reference);
}
