/**
 * <p>
 * 内省范围授权策略的宿主实现：调用方受信登记（{@code introspection_caller_trusted}）与
 * 目标可内省登记（{@code introspection_exposable}）、跨客户端限流与审计。
 * </p>
 *
 * <p>框架只提供策略端口与 fail-closed 默认值（同 client）；本包提供「谁可以自省谁」的登记判定，
 * 所有入口默认关闭（{@code spark.iam.introspection.scope.enabled=false}），关闭即回到现状。</p>
 *
 * <p>协议语义（端点、错误码、响应字段）仍由框架与授权服务器负责，本包不得改动内省响应形态：
 * 范围外与未知令牌必须继续不可区分（RFC 7662 §2.2）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;
