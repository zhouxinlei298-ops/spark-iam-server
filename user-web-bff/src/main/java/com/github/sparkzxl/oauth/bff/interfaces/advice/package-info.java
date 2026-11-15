/**
 * Web BFF 全局异常处理。
 *
 * <p>BFF 当前没有全局 {@code @RestControllerAdvice}，由认证 Filter 与
 * {@code ResponseStatusException} 承担路由错误边界；后续如需新增全局 exception handler，
 * 必须固定放在本包，禁止下沉到 {@code application}、{@code domain} 或 {@code infrastructure}。</p>
 */
package com.github.sparkzxl.oauth.bff.interfaces.advice;
