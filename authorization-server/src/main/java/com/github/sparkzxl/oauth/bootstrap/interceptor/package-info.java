/**
 * 进程级 Web 拦截器。
 *
 * <p>只存放跨子域或部署框架技术拦截器；子域守卫仍留在对应
 * {@code infrastructure/security}，注册与顺序统一在 {@code bootstrap/config}。</p>
 */
package com.github.sparkzxl.oauth.bootstrap.interceptor;
