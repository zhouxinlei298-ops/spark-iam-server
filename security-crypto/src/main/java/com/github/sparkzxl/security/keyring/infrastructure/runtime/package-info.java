/**
 * 运行期密钥环核心。
 *
 * <p>集中维护密钥注册表、版本化格式、AES/HMAC 编解码、purpose 服务与 Spring 配置。
 * 材料对象保持包级可见，业务模块只能依赖 {@code com.github.sparkzxl.security.keyring.api}。</p>
 */
package com.github.sparkzxl.security.keyring.infrastructure.runtime;
