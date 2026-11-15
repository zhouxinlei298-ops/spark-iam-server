package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * <p>
 * 当前受信操作者读取端口
 * </p>
 * <p>
 * 只回答"当前请求由谁发起"，供审计引用等场景使用；请求上下文与框架身份类型属于 infrastructure 细节。
 * 未绑定受信上下文或主体缺失时 fail-closed，不回退到宿主默认值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface CurrentActorProvider {

    /**
     * 读取当前受信操作者的主体标识。
     *
     * @return 非空主体标识
     * @throws IllegalStateException 未绑定受信上下文或主体缺失时抛出
     */
    String requiredActorSubjectId();
}
