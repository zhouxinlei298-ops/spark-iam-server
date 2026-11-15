package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;

/**
 * 应用客户端密钥服务。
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
     * 查询应用列表。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecretView> listByApplication(String appId);
}
