package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;

/**
 * 应用客户端密钥服务。
 *
 * <p>生成、轮换、吊销对管理端内置客户端（{@code master}）一律拒绝：它的密钥明文由部署配置管理、
 * 供 BFF 登录使用，不随库轮换（ADR-0018）。查看列表与下载当前有效密钥不受此限。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface ApplicationClientSecretService {

    /**
     * 生成。
     *
     * @param appId     应用ID
     * @param expiresAt 过期时间参数
     * @return 处理结果
     */
    ApplicationClientSecretIssueResult generate(String appId, LocalDateTime expiresAt);

    /**
     * 轮换。
     *
     * @param appId     应用ID
     * @param expiresAt 过期时间参数
     * @return 处理结果
     */
    ApplicationClientSecretIssueResult rotate(String appId, LocalDateTime expiresAt);

    /**
     * 撤销。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    boolean revoke(Long id);

    /**
     * 查询应用列表；读取前顺带把已过宽限期的过渡密钥整理为已吊销（状态机闭合，ADR-0018）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecretView> listByApplication(String appId);

    /**
     * 下载应用当前有效客户端密钥（ADR-0018）：仅服务端应用，且镜像必须与有效哈希行一致；
     * 读取前与 {@link #listByApplication(String)} 同源，顺带整理已过宽限期的过渡密钥。
     *
     * @param appId 应用ID
     * @return 附件文件名与两行文本内容（appId、clientSecret）
     */
    ApplicationSecretDownloadResult downloadCurrentSecret(String appId);
}
