package com.github.sparkzxl.oauth.administration.shared.contract.token;

import java.util.List;

/**
 * 授权记录查询对象。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface AuthorizationRecordQuery {

    /**
     * 查询（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<AuthorizationRecordSnapshot> findByAppId(String appId);

    /**
     * 撤销（按应用ID）。
     *
     * @param appId 应用ID
     * @return 受影响行数
     */
    int revokeByAppId(String appId);
}
