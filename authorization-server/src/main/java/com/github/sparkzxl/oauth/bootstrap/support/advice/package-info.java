/**
 * 进程级 HTTP 异常处理。
 *
 * <p>集中放置 {@code @RestControllerAdvice} 与全局异常处理器，统一把应用异常、
 * 协议异常和基础设施异常转换为对外响应；不得下沉到业务子域。</p>
 */
package com.github.sparkzxl.oauth.bootstrap.support.advice;
