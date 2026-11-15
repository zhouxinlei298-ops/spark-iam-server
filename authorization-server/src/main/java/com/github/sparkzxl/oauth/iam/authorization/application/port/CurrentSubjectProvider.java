package com.github.sparkzxl.oauth.iam.authorization.application.port;

import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;

/**
 * <p>
 * 当前受信主体读取端口。
 * </p>
 * <p>
 * 应用层只消费领域主体快照；请求上下文、Token 解析与框架身份类型都属于宿主 infrastructure 细节。
 * 缺少受信上下文或不完整时必须 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface CurrentSubjectProvider {

    /**
     * 读取当前请求的受信主体快照。
     *
     * @return 受信主体
     * @throws IllegalStateException 缺少受信上下文或主体不可用时抛出
     */
    AuthenticatedSubject currentSubject();
}
