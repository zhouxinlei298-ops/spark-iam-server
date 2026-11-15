/**
 * <p>
 * IAM 协议子域的基础设施装配。本包只做 bean 装配与条件开关，不承载协议规则或业务判定。
 * </p>
 *
 * <p>分类（每个关注点一个配置类，不再按"历史命名"拆散）：</p>
 *
 * <table border="1">
 *   <caption>协议装配类分类</caption>
 *   <tr>
 *     <th>关注点</th><th>配置类</th><th>生效条件</th><th>职责</th>
 *   </tr>
 *   <tr>
 *     <td>协议核心</td>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloProtocolCoreConfiguration}</td>
 *     <td>{@code spark-iam.enabled=true}</td>
 *     <td>客户端认证链（basic / post / public，逐 provider 加策略与失败计数装饰）、协议策略链与
 *         {@code ApolloProtocolPolicyProperties}</td>
 *   </tr>
 *   <tr>
 *     <td>签名密钥</td>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloSigningKeyConfiguration}</td>
 *     <td>{@code spark-iam.enabled=true} 且 {@code key-mode=provided}</td>
 *     <td>文件托管（managed 关闭）与数据库托管（managed 开启）两条互斥分支的 JWK provider / JWK source</td>
 *   </tr>
 *   <tr>
 *     <td rowspan="3">特性装配</td>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloExtensionGrantConfiguration}</td>
 *     <td>{@code spark-iam.authorization-server.enabled=true}（ticket 分支另需 social ticket 开关）</td>
 *     <td>显式声明的扩展 grant handler（password / CA / social ticket）</td>
 *   </tr>
 *   <tr>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloSsoTenantIsolationConfiguration}</td>
 *     <td>SSO 特性开启</td>
 *     <td>授权端点上的跨租户 SSO 隔离过滤器及其注册</td>
 *   </tr>
 *   <tr>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloTokenReplayAuditConfiguration}</td>
 *     <td>{@code spark-iam.security-audit.enabled=true}</td>
 *     <td>refresh token 重放审计事件映射（授权服务器事件发布器的后处理器）</td>
 *   </tr>
 *   <tr>
 *     <td>协议安全</td>
 *     <td>{@link com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.
 *         ApolloProtocolSecurityConfiguration}</td>
 *     <td>{@code spark-iam.enabled=true} 且存在 Spring Security</td>
 *     <td>协议端点专属 SecurityFilterChain（最高优先级，仅匹配白名单端点）</td>
 *   </tr>
 * </table>
 *
 * <p>新增装配时先判断属于上表哪一个关注点：能并入现有配置类就并入，确属新关注点才新增类，
 * 并同步维护本表（避免再次出现"同一关注点被拆成多个类"）。</p>
 */
package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;
