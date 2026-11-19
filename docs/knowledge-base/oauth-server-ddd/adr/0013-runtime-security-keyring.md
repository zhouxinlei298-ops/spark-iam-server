# ADR-0013：用途化运行期 Keyring 与新格式

- 日期：2026-10-07
- 状态：按当前对话批准方案实施；真实环境清理与发布验收未执行
- 基线：[实施计划](../../../implementation-plans/024-security-keyring-implementation-plan-20261007.md)

运行期 AES/HMAC 材料过去由多个业务服务直接读取，格式缺少统一用途、版本和 AAD。采用七个稳定 purpose、两个算法、32-byte 标准 Base64 材料，以及 k1 带 keyId/version 的 AES/HMAC 新格式。AES AAD 固定 UTF-8 字段与 0x1F 分隔；HMAC 验证使用 constant-time digest compare。不存在旧格式 decoder 或 AES-128/192 兼容。

运行时对象与密码原语位于新 `security-crypto` 技术库。BFF/Authorization Server 仅导入同一装配和 purpose API；库不拥有业务身份、会话或数据库模型。`shared-kernel` 保留 Header 词汇，不放 Spring bean。独立模块用于跨 BFF/授权服务器共享基础设施，避免扩大 shared-kernel，也避免 BFF 反向依赖授权服务器。发布必须同批切换 signer/verifier。

同一 purpose/version 只对应一个可读 keyId，匹配仅接受 purpose/version 的 registry 契约。全局 keyId 唯一，同 purpose 只有一个 ACTIVE。所有 purpose 必须显式登记，禁止隐式旧来源回退；材料解析只接受登记项的 env/file/property 引用，新算法/长度与格式校验保持 fail-closed。

威胁边界覆盖跨用途材料复用、密文/AAD 替换、版本混淆、旧 MAC 重放、材料泄露及清理范围扩大。清理采用独立本机 main、精确环境登记、advisory lock、固定四表白名单、冻结声明与持久化 pending marker；不在应用启动时连接清理数据库。标记/数据库跨资源无法原子提交，pending 存在时禁止自动重放并要求人工检查。

代价是旧数据不可读，必须在启用新写入前完成受控 dev/test 重置及外部载体处理。真实数据库、Nacos、Redis、OSS、第三方登录和真实设备不在本次离线验收内。OSS 实际消费方切换另行完成，不扩大为存量迁移。

配置、运行手册、退役及验证边界见 [runtime-keyring.md](../../security/runtime-keyring.md)。

## 2026-10-07 配置入口收敛

按用户后续指令取消旧配置路径自动映射，删除 LegacySecurityKeyMaterialAdapter 与 SMTP 旧材料配置绑定。registry 仅消费 spark.iam.security.keyring.keys 显式登记；env/file/property 仍为受控材料来源，property 不再意味着自动兼容旧配置。
