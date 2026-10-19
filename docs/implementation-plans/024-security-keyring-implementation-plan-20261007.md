> 后续本地交付：使用 local-security/test.env 保存本地/开发/测试共用的新材料，生产独立生成且无历史清理。完成本地材料演练、完整服务启动与公开协议检查；远端环境未执行。上线步骤与证据见 ../deploy/security-crypto-rollout-20261007.md。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 2026-10-07 后续指令覆盖：彻底统一配置入口。已删除 LegacySecurityKeyMaterialAdapter 和 SMTP 旧密钥配置绑定；下文关于短期 legacy source adapter/fallback 的描述仅保留为历史方案，不再是当前实施要求。所有用途必须从 apollo.security.keyring.keys 显式登记，property: 仅作为显式材料引用。

# 运行期密钥 Keyring 收敛实施计划

- 日期：2026-10-07
- 状态：已由 2026-10-07 当前对话批准实施；离线实现与验证记录见 [运行手册](../knowledge-base/security/runtime-keyring.md)，真实环境清理与发布验收尚未执行
- 范围：`apollo-user-center` 运行期密钥元数据、配置适配、运行时读取入口和新格式约定
- 当前约束：暂不做历史数据迁移；当前环境未发生密钥泄露；OSS 尚未进入 dev / test，不存在 OSS sealed credential 历史数据；social login 相关表当前无数据，本次清空范围不包含 social login
- 已确认决策：legacy 算法不兼容，历史密钥直接退役；BFF signer 和 verifier 必须同批发布；stale TOTP enrollment key 配置直接退役；由本地进程连接 dev / test 环境执行一次性受控清空；审计相关历史表可清空，`sys_login_log` 除外

## 1. 背景与目标

当前运行期密钥分散在多个 Properties、`@Value` 和部署配置路径中。相关能力包括：

| 能域 | 当前配置语义 | 目标 purpose |
| --- | --- | --- |
| 附加验证 secret 加密 | `spark-iam.verification.encryption-key` | `VERIFICATION_SECRET_ENCRYPTION` |
| BFF 租户上下文签名 | `spark-iam.bff.tenant-context-signing-secret` | `BFF_TENANT_CONTEXT_SIGNING` |
| 安全审计 opaque reference | `spark-iam.security-audit.reference-hmac-secret` | `AUDIT_REFERENCE_HMAC` |
| Social subject 摘要 | `apollo.social-login.subject-hmac.secret` | `SOCIAL_SUBJECT_HMAC` |
| Social secret store 加密 | `apollo.social-login.secret-store.nacos.encryption-key` | `SOCIAL_SECRET_STORE_ENCRYPTION` |
| Tenant SMTP password 加密 | `tenant-email.secret-store.nacos.encryption-keys.*` | `TENANT_EMAIL_PASSWORD_ENCRYPTION` |
| OSS credential sealing | `APOLLO_OSS_SEALING_KEY` / 受控 key file | `OSS_CREDENTIAL_SEALING` |

OSS sealing key 只纳入长期契约登记。因 OSS 尚未进入 dev / test，本计划不安排 OSS 存量清空、re-seal 或消费方切换。

TOTP enrollment pending material 复用 `VERIFICATION_SECRET_ENCRYPTION`，不新增 purpose。历史生成器输出的 stale
`spark-iam.authorization-server.totp-enrollment.encryption-key` 配置已确认退役，不得迁移到 keyring。

本计划的目标：

1. 建立稳定的 `SecurityKeyPurpose` / `SecurityKeyDescriptor` 元数据模型。
2. 建立 `SecurityKeyringProperties` 配置适配层。
3. 建立 `RuntimeSecurityKeyRegistry` 作为唯一运行期密钥读取入口。
4. 统一长期算法集合、Base64 材料规则和带版本的新格式。
5. 短期允许 keyring 从旧配置路径读取符合新契约的 material，但不兼容 legacy 算法和旧数据格式。
6. 明确生产化前的受控清空、new-only 收敛和长期退役边界。

非目标：

- 不执行普通 schema migration；受控 startup runner 只执行第 12 章声明的数据清理。
- 不主动轮换第三方 Social client secret、OSS AK/SK 或 SMTP password；清空后由环境重新录入。
- 不在本计划中提交任何真实密钥、临时 YAML 或测试环境敏感值。
- 不把 OAuth / OIDC 非对称签名私钥纳入第一阶段对称 keyring。

## 2. 长期算法与形态约定

### 2.1 算法集合

| 场景 | 长期算法 | 约束 |
| --- | --- | --- |
| 对称加密 | AES-256-GCM | 32-byte key，12-byte IV，128-bit GCM tag，必须使用 AAD |
| MAC / 短期签名 / 摘要 | HMAC-SHA-256 | 32-byte key，输出带 key version |
| 主密钥派生，预留 | HKDF-SHA-256 | 只用于受控 root material 派生 purpose-bound key |
| OAuth / OIDC 协议签名 | ES256 | P-256 私钥走部署 secret，JWKS 只发布公钥 |

第一阶段 `SecurityKeyAlgorithm` 只定义：

```text
AES_256_GCM
HMAC_SHA_256
```

不定义 `AES_GCM_128` / `AES_GCM_192`。legacy 算法不兼容；历史 AES-128 / AES-192 key 与受其保护的数据按第 12 章清空退役。

`ES256` 和 `HKDF_SHA_256` 可在文档和模型注释中预留，但不进入第一阶段运行期实现。

禁止新增：

```text
AES-CBC + 自定义 MAC
AES-ECB
DES / 3DES
HMAC-SHA-1
裸 SHA-256 当 MAC
MD5 / SHA-1
自研加密格式
无 keyVersion 的可轮换新密文
AES-128-GCM
AES-192-GCM
```

### 2.2 material 规则

所有第一阶段新 key material 统一为：

```text
SecureRandom 生成 32 bytes
标准 Base64 编码
Base64 解码后必须正好 32 bytes
```

生成工具提供 purpose 化入口，例如：

```text
--purpose VERIFICATION_SECRET_ENCRYPTION
--purpose AUDIT_REFERENCE_HMAC
```

工具只输出到 stdout 或受控本地文件，不自动写仓库配置。输出内容必须提示保存到部署 secret 存储，不能提交到 Git。

生成器必须使用平台默认 `SecureRandom`，不得指定确定性 PRNG。受控文件输出只允许创建新文件，拒绝覆盖，并设置 owner-only 权限。

### 2.3 AES-256-GCM 新格式

文本型 envelope 统一为：

```text
k1.<keyId>.<keyVersion>.<ivBase64Url>.<ciphertextAndTagBase64Url>
```

二进制型 envelope 统一为：

```text
magic + formatVersion + keyIdLength + keyId + keyVersion + iv + ciphertext + tag
```

AAD 必须由 purpose-specific crypto service 构造，字段顺序、分隔符和编码固定：

```text
purpose 0x1F keyId 0x1F ASCII(keyVersion) 0x1F recordType 0x1F tenantScope
```

编码统一为 UTF-8；`tenantScope` 第一版固定为 `GLOBAL`。tenantId 不进入 AAD；跨租户访问由服务层 fail-closed 校验。
`keyId` 只允许 `[a-z0-9-]{3,64}`，字段值不得包含 `0x1F`。不同 purpose 不得共用同一 keyId。同一 purpose 的不同版本必须能够表达：

```text
activeVersion  新写入使用
readVersions   允许解密的历史版本
```

### 2.4 HMAC-SHA-256 新格式

输出统一为：

```text
k1.<keyId>.<keyVersion>.<base64UrlHmac>
```

已确认可清空的历史数据不保留旧格式验证逻辑。审计引用历史数据按第 12 章清空；新事件直接使用新格式。 HMAC 校验必须使用 constant-time compare，例如 `MessageDigest.isEqual`。

```text
auditReferenceEpoch=1  retired；对应历史数据已确认清空，不再读取
auditReferenceEpoch=2  current；新事件唯一写入 epoch
```

### 2.5 materialRef 规则

第一版只支持显式受控来源：

```text
env:VARIABLE_NAME
file:/run/secrets/example
property:legacy.property.name
```

`materialRef` 只描述来源，不承载 material。

不建议第一阶段支持：

```text
vault:
kms:
nacos-secret:
```

后续如需外部 KMS / Vault / Nacos secret source，应单独定义 source SPI、缓存、权限、审计和故障语义。

## 3. 核心模型

### 3.1 SecurityKeyPurpose

`SecurityKeyPurpose` 是稳定枚举，表达“密钥为什么存在”。

第一阶段定义：

```text
VERIFICATION_SECRET_ENCRYPTION      AES_256_GCM
BFF_TENANT_CONTEXT_SIGNING          HMAC_SHA_256
AUDIT_REFERENCE_HMAC                HMAC_SHA_256
SOCIAL_SUBJECT_HMAC                 HMAC_SHA_256
SOCIAL_SECRET_STORE_ENCRYPTION      AES_256_GCM
TENANT_EMAIL_PASSWORD_ENCRYPTION    AES_256_GCM
OSS_CREDENTIAL_SEALING              AES_256_GCM
```

purpose 决定默认算法。业务代码不得为同一 purpose 临时引入其他算法。

### 3.2 SecurityKeyDescriptor

`SecurityKeyDescriptor` 只保存元数据，不保存 material。

建议字段：

```text
keyId
purpose
algorithm
writeVersion
readVersions
status
required
scope
```

约束：

- `keyId` 是长期稳定逻辑名，不等于环境变量名。
- `keyId` 全局唯一；同一 purpose 同时只允许一个 `ACTIVE` keyId。
- `writeVersion` 表示新写入使用的版本。
- `readVersions` 包含可解密或验证的历史版本。
- `writeVersion` 必须存在于 `readVersions`；`READ_ONLY` descriptor 禁止 write。
- `status` 初始支持 `ACTIVE`、`READ_ONLY`、`DISABLED`。
- `scope` 第一版只允许 `GLOBAL`。
- descriptor 的 `toString()` 只输出元数据。

### 3.3 RuntimeSecurityKey

`RuntimeSecurityKey` 是运行时对象，持有解析后的 material。

`RuntimeSecurityKey` 是 security infrastructure 内部对象，不向业务模块暴露。

内部能力：

```text
descriptor()
copyMaterial()
secretKey()
```

安全约束：

- `toString()` 不输出 material。
- 不提供便于日志输出的 `materialAsString()`。
- `copyMaterial()` 返回副本，避免调用方清零影响 registry 内部状态。
- 异常、日志、metrics tag、Actuator、管理接口不得包含 material。
- 不承诺 JVM 内所有副本可可靠清零；安全边界以不暴露对象、不记录内容、不进入序列化为准。

### 3.4 SecurityKeyringProperties

统一配置前缀建议为：

```yaml
apollo:
  security:
    keyring:
      fail-fast: true
      validate-on-startup: false
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          material-ref: env:EXAMPLE_VERIFICATION_KEY
          active-version: 2
          read-versions: [1, 2]
          versions:
            1: property:spark-iam.verification.encryption-key
            2: env:EXAMPLE_VERIFICATION_KEY_V2
```

说明：

- `material-ref` 可作为单版本场景的简写。
- `versions` 用于多版本兼容。
- `active-version` 必须存在于可用版本中。
- `validate-on-startup` 初始建议 `false`，避免功能未启用时因缺少 secret 阻塞应用启动；相关业务功能启用时必须使用时 fail-closed。
- `fail-fast=true` 表示使用 `requireForRead()` / `requireForWrite()` 时，missing、invalid format、invalid length 必须失败。

配置加载时必须校验：

1. `keyId` 全局唯一且匹配 `[a-z0-9-]{3,64}`。
2. 同一 purpose 只有一个 `ACTIVE` keyId。
3. 同一 materialRef 不允许绑定多个 keyId。
4. `writeVersion` 必须存在于 `versions` 和 `readVersions`。
5. `readVersions` 无重复且版本为正整数。
6. 新写入 material 只允许 32 bytes。
7. 不同 keyId 解析后的 material 不允许相同。

### 3.5 RuntimeSecurityKeyRegistry 与 purpose-specific crypto service

`RuntimeSecurityKeyRegistry` 是 security infrastructure 内部唯一运行期读取入口；业务模块不得直接注入。

内部核心 API：

```java
SecurityKeyDescriptor descriptor(SecurityKeyPurpose purpose);

RuntimeSecurityKey requireForRead(SecurityKeyPurpose purpose, int version);

RuntimeSecurityKey requireForWrite(SecurityKeyPurpose purpose);
```

职责：

1. 读取 `SecurityKeyringProperties`。
2. 解析 `materialRef`。
3. 校验 Base64、原始字节数和算法匹配。
4. 按 `purpose + version` 缓存 runtime key。
5. 提供稳定错误分类：`MISSING`、`INVALID_FORMAT`、`INVALID_LENGTH`、`DISABLED`、`SOURCE_UNAVAILABLE`。

错误信息不得包含 material、完整 materialRef 中的环境变量值或 secret file 内容。

业务模块只能依赖以下 purpose-specific crypto service：

| service | 允许操作 |
| --- | --- |
| `VerificationSecretCipher` | verification credential 和 pending enrollment material 的 AES-GCM 加解密 |
| `BffTenantContextSigner` / verifier | tenant context canonical HMAC sign / verify |
| `AuditReferenceHasher` | audit opaque reference HMAC |
| `SocialSubjectHasher` | social subject HMAC |
| `SocialSecretStoreCipher` | social secret envelope 加解密 |
| `TenantEmailPasswordCipher` | SMTP password AES-GCM 加解密 |
| `OssCredentialSealer` | OSS credential seal / unseal |

这些 service 统一构造算法参数、AAD、canonical bytes 和 versioned envelope。业务模块不得自行拿到 `SecretKey` 后实现加密、MAC、AAD 或格式解析。

## 4. 现有系统兼容策略

### 4.1 兼容目标

legacy 算法和历史密钥不兼容，直接退役；本计划不做 legacy 算法兼容层，也不保留旧格式 decoder。受保护的存量数据按第 12 章清空。

短期只保留 legacy material source adapter，用于从旧配置路径读取 32-byte AES-256 / HMAC material；它不是旧算法兼容层，也不是旧格式 decoder。

配置兼容策略：

1. 新 keyring 配置存在时，registry 使用新契约。
2. 新契约未配置时，registry 可通过内置 legacy adapter 读取旧配置路径。
3. legacy adapter 只接受新契约允许的算法和长度。
4. legacy AES-128 / AES-192、无版本旧密文和历史 HMAC 输出一律不兼容。
5. purpose 显式进入新 keyring 后，该 purpose 不得继续走隐式 legacy fallback。

发布策略：

1. BFF signer 和 verifier 必须同批发布，不允许只切换一端。
2. 受影响存量数据在启动受控 runner 清空后，才允许新写入开启。
3. 清空执行期间必须冻结业务写入，避免旧 key 再次产生新数据。

### 4.2 legacy 映射

| keyId | purpose | legacy 配置 |
| --- | --- | --- |
| `verification-secret` | `VERIFICATION_SECRET_ENCRYPTION` | `spark-iam.verification.encryption-key` |
| `bff-tenant-context` | `BFF_TENANT_CONTEXT_SIGNING` | `spark-iam.bff.tenant-context-signing-secret` |
| `audit-reference` | `AUDIT_REFERENCE_HMAC` | `spark-iam.security-audit.reference-hmac-secret` |
| `social-subject` | `SOCIAL_SUBJECT_HMAC` | `apollo.social-login.subject-hmac.secret` |
| `social-secret-store` | `SOCIAL_SECRET_STORE_ENCRYPTION` | `apollo.social-login.secret-store.nacos.encryption-key` |
| `tenant-email` | `TENANT_EMAIL_PASSWORD_ENCRYPTION` | `tenant-email.secret-store.nacos.encryption-keys.*` |
| `oss-sealing` | `OSS_CREDENTIAL_SEALING` | `APOLLO_OSS_SEALING_KEY` / `apollo.oss.runtime.sealing-key-file` |

legacy adapter 只允许在 keyring infrastructure 中感知旧路径。业务服务不得继续直接读取旧 material getter。

stale `spark-iam.authorization-server.totp-enrollment.encryption-key` 不进入 legacy mapping；直接从配置模板、生成器和部署清单退役。

### 4.3 特殊边界

#### OAuth / OIDC signing key

OAuth signing key 涉及非对称私钥、JWKS、issuer 和协议轮换，生命周期不同于对称 keyring。

第一阶段不迁移。后续可定义：

```text
OIDC_PROTOCOL_SIGNING
algorithm=ES256
```

但仍应有独立的 protocol signing key service / JWKS publish 流程。

#### Data protection key

Data protection 已有 `keyReference`、`keySourceRef`、key version 和 KeyProvider 模型。

第一阶段只登记边界，不接管其密钥所有权。未来若需要桥接，可以让 data protection 的 KEK source 实现 keyring source SPI，但不能把业务数据 keyReference 简化成 Apollo keyring 的 purpose。

#### OSS credential

keyring 只接管 OSS sealing key material。

OSS access key、secret key、service account、bucket 配置和 sealed credential 文件仍属于 OSS runtime。不要把外部 OSS credential 本身登记为 keyring material。

## 5. 实施阶段

### Phase 0：配置卫生与评审冻结

目标：先消除敏感配置进入仓库的风险。

工作项：

1. 确认当前未跟踪 temp YAML 不入库。
2. 将本地真实 material 移到未跟踪 `.env`、owner-only 本地文件或部署 secret 存储。
3. 文档和部署模板只允许 `materialRef` 或环境变量名。
4. 冻结 purpose 命名、算法集合、envelope 格式和 AAD 规则。

验收：

- Git diff 不包含真实 material。
- 配置模板不包含具体密钥值。
- 文档明确 purpose 与算法映射。

### Phase 1：建立元数据与 registry

目标：先落新契约骨架与 purpose-specific crypto service，不改变业务行为。

工作项：

1. 新增 `SecurityKeyPurpose`。
2. 新增 `SecurityKeyAlgorithm`。
3. 新增 `SecurityKeyDescriptor`。
4. 新增 `RuntimeSecurityKey`。
5. 新增 `SecurityKeyringProperties`。
6. 新增 `SecurityKeyMaterialRefResolver`。
7. 新增 `RuntimeSecurityKeyRegistry`。
8. 新增第 3.5 节定义的 purpose-specific crypto service 接口或空实现边界。

实现约束：

- Java 8。
- `@ConfigurationProperties` 落在 infrastructure。
- Spring bean 只有一个构造器。
- registry 不要求启动时必须存在所有 key。

测试：

1. purpose -> algorithm 映射。
2. 32-byte Base64 校验。
3. `env:` / `file:` / `property:` materialRef 解析。
4. file source 拒绝符号链接、group/others 可读和超长文件。
5. descriptor `toString()` 不含 material。
6. runtime key `toString()` 不含 material。
7. missing / invalid format / invalid length 错误分类。
8. duplicate keyId / duplicate ACTIVE purpose / duplicate materialRef。
9. duplicate resolved material。
10. `requireForRead` 拒绝 `readVersions` 外版本。
11. `requireForWrite` 拒绝 `READ_ONLY` / `DISABLED`。
12. legacy AES-128 / AES-192 直接拒绝。

### Phase 2：legacy adapter 与消费方准备

目标：让 registry 短期读取旧配置路径，但不得兼容 legacy 算法或旧数据格式。

工作项：

1. 实现旧配置路径映射。
2. 为 tenant email 支持多 version material map。
3. 为 social subject 支持 keyVersion。
4. 预留 OSS environment variable 优先、受控 key file fallback 的接入边界；因 OSS 尚未进入 dev / test，不实现消费方切换。
5. 提供第 3.5 节定义的 purpose-specific crypto service，业务模块不得直接依赖 registry。

验收：

- 旧配置存在、新配置不存在，且 material 为 32-byte 新契约算法时，registry 能解析 legacy material。
- 新配置存在时，新配置优先。
- 新旧配置同时存在时，行为必须显式可测，不允许静默不确定性。
- legacy AES-128 / AES-192、旧无版本密文、旧 HMAC 输出全部拒绝。

### Phase 3：引入带 version 的工具类

目标：提供新格式基础设施；不实现旧格式 decoder。

工作项：

1. 新增 AES-256-GCM envelope 编解码工具。
2. 新增 HMAC-SHA-256 versioned 输出工具。
3. 统一 Base64Url 输出。
4. 统一 AAD 构造规则。
5. 定义 HMAC canonical bytes 与 constant-time compare 工具。

工具边界：

- 新工具只负责格式和密码原语，不直接读取配置。
- 业务服务只能通过 purpose-specific crypto service 使用密钥。
- 不实现旧格式 decoder；受保护历史数据由第 12 章 startup runner 清空退役。

测试：

1. AES envelope round-trip。
2. GCM tag 被篡改时失败。
3. AAD 不匹配时失败。
4. keyId 或 keyVersion 缺失 / 非法时失败。
5. HMAC versioned output round-trip。
6. HMAC verification 使用指定 version。
7. HMAC canonical bytes golden vector。
8. HMAC compare 对篡改输入返回 false。

### Phase 4：按消费方切换读取入口

目标：消费方不再直接读取分散 material，也不再依赖旧数据格式。

建议顺序：

| 顺序 | 消费方 | 原因 |
| --- | --- | --- |
| 1 | verification encryption | 范围清晰，适合验证 registry |
| 2 | BFF tenant-context signing | signer 和 verifier 必须同批发布；横切 `/admin/**`，需要重点回归 |
| 3 | audit reference HMAC | 影响审计引用格式 |
| 4 | social subject HMAC | 已有 keyVersion |
| 5 | social secret store | 涉及 Nacos 与数据库两个数据面 |
| 6 | tenant email encryption | 已有 password keyVersion |
| 7 | OSS sealing key | 暂缓；OSS 尚未进入 dev / test，上线时直接按新契约初始化 |

每个消费方单独提交、单独回归；BFF signer 和 verifier 属于同一发布单元，不做单端替换。

### Phase 5：新写入使用带 version 新格式

目标：在受控 startup runner 清空历史数据后，新数据只进入新格式。

工作项：

1. verification secret 新加密使用 AES-256-GCM v1 envelope。
2. tenant email 新加密使用 AES-256-GCM v1 envelope。
3. social secret store 新加密使用 AES-256-GCM v1 envelope。
4. OSS 首次部署时，seal 写路径直接使用带 keyId / keyVersion 的新格式；本阶段无存量 re-seal 工作。
5. audit 新事件使用 `AUDIT_REFERENCE_HMAC` 新 versioned HMAC；历史 audit 数据由 startup runner 清空。
6. social subject 新 HMAC 使用新 keyVersion。

本阶段不做批量迁移，也不做旧格式读取。

### Phase 6：受控清空与 new-only 收敛

此阶段执行第 12 章受控 startup runner，清空 verification、tenant email 和审计相关历史数据；`sys_login_log` 除外。完成后进入 new-only。

### Phase 7：旧配置与旧 key 退役

目标：完成兼容期后收敛到唯一入口。

工作项：

1. 移除业务代码对旧 material getter 的访问。
2. 删除旧 Properties 中的 material 字段，或降级为 keyring adapter 专用。
3. 部署配置移除旧环境变量和旧 secret version。
4. secret store 删除旧 material。
5. 保留只含 keyId、purpose、version、退役时间的 metadata 记录。
6. stale TOTP enrollment key 配置从生成器、模板和部署清单移除。

## 6. 安全暴露控制

### 6.1 日志与异常

禁止输出：

```text
material
Base64 material
secret file 内容
完整环境变量值
完整 keyring YAML value
```

允许输出：

```text
keyId
purpose
algorithm
version
status
materialSourceKind
错误分类
```

### 6.2 Actuator 与管理接口

约束：

1. 不新增 `/actuator/securitykeys`。
2. 不在 admin API 中返回 material。
3. health 只报告 `AVAILABLE / MISSING / INVALID`。
4. 管理页面只展示 metadata 和状态。
5. `/actuator/env` 必须继续 sanitize secret 相关 property。

### 6.3 代码边界

业务模块只能依赖：

```text
SecurityKeyPurpose
SecurityKeyDescriptor
RuntimeSecurityKeyRegistry
或 purpose-specific accessor
```

业务模块不得依赖：

```text
SecurityKeyringProperties
materialRef resolver
legacy Properties material getter
```

## 7. 现有数据最终策略

结论：**不做历史数据迁移，也不实现旧格式 decoder；进入 new-only 前执行一次受控清空。**

legacy 算法不兼容，历史 AES-128 / AES-192 key 与旧密文、旧 HMAC 输出直接退役。当前尚未上生产、未发生密钥泄露，因此这不是泄露响应，而是生产化前的环境收敛。

### 7.1 最终数据策略

| 数据 / 用途 | 策略 | 说明 |
| --- | --- | --- |
| Verification credential / pending MFA material | 受控清空 | 用户后续重新绑定；新写入只用 `AES_256_GCM` v1 envelope |
| Tenant SMTP password | 清空敏感字段或重置 dev 配置 | 新保存值只用新 AES-256-GCM envelope |
| Security audit reference | 清空审计相关历史表 | `sys_login_log` 除外；新审计引用直接使用 versioned HMAC |
| Social subject / social secret | 不清理 | 当前 `sys_social_user` 与 provider 配置表无数据；后续启用直接新契约 |
| OSS sealed credential | 不清理 | OSS 尚未进入 dev / test；上线时直接新契约 |
| BFF tenant context | 直接切换 signer / verifier | 同批发布，不存在需要迁移的历史 tenant-context MAC |

清空范围和执行方式以第 12 章为准。`sys_login_log` 不属于 keyring 受保护密文，且具有保留价值，必须排除在 `RESET_SENSITIVE` 和 `RESET_AUDIT` 之外。

BFF signer / verifier 切换当天，携带旧 MAC 的已发上下文会 fail-closed；受影响用户重新登录或重新建立 BFF 会话。不允许为了保留旧请求而增加旧 verifier 路径。

### 7.2 不采用的做法

1. 不实现旧格式 decoder。
2. 不做 lazy re-encrypt、lazy rehash 或 re-seal。
3. 不为兼容 legacy AES-128 / AES-192 增加读取路径。
4. 不把旧 key 作为隐藏 fallback 长期存在。
5. 不在业务写入未冻结时执行清空。

## 8. 配置示例

### 8.1 单版本新 key

```yaml
apollo:
  security:
    keyring:
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          material-ref: env:APOLLO_VERIFICATION_KEY_V2
```

### 8.2 旧 key 只读、新 key 写入

```yaml
apollo:
  security:
    keyring:
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          active-version: 2
          read-versions: [1, 2]
          versions:
            1: property:spark-iam.verification.encryption-key
            2: env:APOLLO_VERIFICATION_KEY_V2
```

### 8.3 tenant email 多版本

```yaml
apollo:
  security:
    keyring:
      keys:
        tenant-email:
          purpose: TENANT_EMAIL_PASSWORD_ENCRYPTION
          active-version: 3
          read-versions: [1, 2, 3]
          versions:
            1: property:tenant-email.secret-store.nacos.encryption-keys.1
            2: property:tenant-email.secret-store.nacos.encryption-keys.2
            3: env:APOLLO_SMTP_PASSWORD_KEY_V3
```

以上示例只包含变量名和逻辑版本，不包含 material。

## 9. 已确认决策点

本章记录已确认决策，不再作为待定项。

1. **`materialRef` 第一版只支持 `env:`、`file:`、`property:`。**
   外部 KMS / Vault / Nacos secret source 后续单独定义 SPI。

2. **legacy 算法不兼容，历史 key 直接退役。**
   第一阶段算法只有 `AES_256_GCM` 和 `HMAC_SHA_256`，material 均为 32 bytes。

3. **短期保留 legacy 配置路径 adapter，但只接受新契约 material。**
   不代表旧算法兼容、旧密文兼容或旧格式 decoder。

4. **进入 new-only 前执行受控清空，不做批量 re-encrypt / rehash / re-seal。**
   verification、tenant email 敏感数据和审计相关历史数据按第 12 章清空；`sys_login_log` 保留。

5. **verification 旧密文不再读取。**
   新写入必须使用带 `keyId` / `keyVersion` 的新格式。

6. **audit reference 直接启用新 epoch / 新格式。**
   历史 audit reference 随相关审计表清空；新事件不兼容旧输出。

7. **tenant email 旧 AES-128 / AES-192 不兼容。**
   新 version 只允许 AES-256-GCM。

8. **BFF signer 和 verifier 必须同批发布。**
   不允许单端 signer 或单端 verifier 上线。

9. **stale TOTP enrollment key 配置直接退役。**
   pending enrollment material 复用 `VERIFICATION_SECRET_ENCRYPTION`。

10. **dev / test 清理由本地受控 startup runner 连接目标环境执行。**
    默认 `NONE`，默认 dry-run，显式确认后才可执行；只允许 dev / test 目标，禁止生产目标；具体见 12.10。

11. **OSS sealing key loader 必须保留文件权限、符号链接和长度校验。**
    纳入 keyring file source 统一实现；因 OSS 尚未进入 dev / test，不阻塞本次清理。

12. **keyring 第一阶段不接管 data protection。**
    只登记独立 keyReference 模型边界。

13. **OAuth / OIDC signing key 第一阶段不纳入。**
    后续独立定义非对称协议签名模型。

## 10. 第一阶段验收标准

### 功能验收

1. `SecurityKeyPurpose` 到算法映射稳定。
2. AES-256-GCM 和 HMAC-SHA-256 material 都必须 Base64 解码后为 32 bytes。
3. registry 只支持 `requireForWrite(purpose)` 和 `requireForRead(purpose, version)`。
4. 新配置优先，legacy 配置路径只作为短期 adapter，且只接受新契约算法和长度。
5. 多版本 key 可表达 active / read-only。
6. duplicate `keyId`、同一 purpose 多个 `ACTIVE` keyId、duplicate `materialRef` 和 duplicate resolved material 均启动失败或 fail-closed。
7. legacy AES-128 / AES-192 material 直接拒绝。
8. `writeVersion` 必须存在于 `readVersions`。
9. 业务模块只能使用 purpose-specific crypto service；不得直接获得 `SecretKey` 后自行实现算法、AAD 或格式解析。
10. 不存在旧格式 decoder；解析 `k1.` 以外的历史密文 / HMAC 输入必须返回不兼容错误。

### 安全验收

1. descriptor 与 runtime key 的 `toString()` 不含 material。
2. 异常信息不含 material。
3. file source 拒绝符号链接和宽松权限。
4. `env:` source 不记录变量值。
5. 新增 AES 和 HMAC 格式都带 version。
6. AES 加密必须绑定 purpose / keyId / keyVersion / recordType / tenantScope 的 AAD。
7. HMAC 验证必须 constant-time compare。
8. 日志、指标、审计报告和 runner 输出不得包含 material、完整密文样例或解密后的敏感值。

### 工程验收

1. `@ConfigurationProperties` 位于 infrastructure。
2. Spring bean 只有一个构造器。
3. 不引入新的未声明 HTTP 前缀。
4. 第一阶段业务代码不执行 schema 变更；runner 只允许第 12 章声明的受控数据清理。
5. 不提交真实密钥、temp YAML 或包含敏感值的测试 fixture。
6. 相关模块通过定向测试或 `mvn -pl authorization-server -am test`。
7. runner 默认关闭；`INSPECT` / `RESET_*` 路径有独立测试覆盖。

## 11. 后续文档

实现启动前应补充：

1. purpose 命名 ADR。
2. AES-256-GCM envelope 格式 ADR。
3. HMAC-SHA-256 versioned output ADR。
4. legacy 配置退役计划。
5. 受控 startup runner 与环境重置运行手册。

本计划批准后，Phase 0 和 Phase 1 可以先行实施；Phase 4 及之后必须按消费方逐项评审和回归。

## 12. 清空型一次性替换方案

评审结论：由本地进程连接 dev / test 环境清理受影响业务数据；安全审计相关历史表也可以清空，但 `sys_login_log` 必须保留。OSS 尚未进入 dev / test，不纳入本次清空范围。因此进入生产前不需要为旧数据实现批量 re-encrypt、rehash 或 re-seal 迁移器。

这会简化 Phase 6：

```text
原可选路径：
  批量 re-encrypt
  lazy re-encrypt
  lazy rehash
  长期旧格式只读

调整为：
  清空受影响业务历史数据
  清理旧外部密文载体
  新环境只初始化新 keyring 和新格式
```

### 12.1 可以清空的数据

| 数据域 | 清理对象 | 清理后影响 | 目标状态 |
| --- | --- | --- | --- |
| MFA / verification | `sys_user_verification_credential` 中的历史 credential 行 | 用户需重新绑定 MFA | 生产初始化后只存在新格式记录 |
| Security audit reference | `sys_iam_audit_record`、`sys_iam_audit_outbox` 的历史数据 | 历史审计引用消失，新审计从新 epoch 开始 | 新写入只用 versioned HMAC；`sys_login_log` 不清空 |
| Social binding | 不适用 | 不适用；`sys_social_user` 当前无数据 | 后续启用时直接使用新 HMAC key version |
| Social client secret | 不适用 | 不适用；provider 配置表当前无数据 | 后续启用时直接写入新 keyring / 新 envelope |
| Tenant SMTP password | dev / test 的 `tenant_email_config` 整行配置 | 租户需重新保存 SMTP 配置 | 新保存值使用新 AES-256-GCM envelope |
| OSS sealed credential | 不适用 | 不适用；OSS 尚未进入 dev / test | OSS 上线时直接使用新 sealing key 和带 version 格式 |
| Redis / 运行时缓存 | 与上述数据相关的缓存、临时绑定状态、验证状态 | 用户重新触发流程 | 不残留旧 key 解密结果 |
| 本地 dev 配置 | 未跟踪 temp YAML、本地 `.env`、旧 key file 中的旧 material | 本地需重新生成 key | 仓库和模板不含 material |

### 12.2 清空边界

最终采用 dev / test 受控重置：清空旧 key 保护的数据和可重建的 tenant email dev 配置；不清理 `sys_login_log`、用户 / 租户基础数据或 OAuth 配置。

可以直接清空：

```text
sys_user_verification_credential
tenant_email_config
sys_iam_audit_record
sys_iam_audit_outbox
```

同时清理：

```text
本地旧 key file
未跟踪 temp YAML
相关 Redis 缓存
```

执行前必须确认没有外键、审计归属、工作流引用或后续联调需要这些配置。runner 不因“模式”扩展表清单；所有目标都必须来自上述白名单。

### 12.3 不应作为 keyring 替换的一部分随意清空

以下数据即使当前是 dev / test，也建议单独决策，不要混入密钥清空脚本；已在本计划中单独决策的 security audit 历史表除外：

| 数据 | 原因 |
| --- | --- |
| `sys_login_log` | 用户已确认保留；该表不属于 keyring 清理范围 |
| OAuth authorization、token、session 记录 | 清空会放大影响面，应由登录/会话清理流程单独处理 |
| 用户、租户、角色、权限基础数据 | 不是旧 key 保护的数据 |
| OAuth client / scope / redirect URI 配置 | 与密钥收敛无关 |
| 应用客户端 secret hash | 使用独立 password / client-secret hashing 契约 |
| data protection policy 和 keyReference | 数据保护拥有独立密钥模型 |
| 生产备份 | 如确需保留，应单独归档或废弃；不应假定清空主库后自动消失 |

`sys_iam_audit_record` 和 `sys_iam_audit_outbox` 已单独确认可清空，但仍只能通过 12.10 的受控 runner 或同等人审操作执行；不得混入普通 SQL 发布，也不得扩大到 `sys_login_log` 或其他审计 / 日志表。

### 12.4 清空型替换的执行顺序

建议顺序：

1. 冻结当前 dev 写入流量。
2. 导出只含数量和 version 分布的迁移前快照，不导出 material。
3. 新 keyring、新格式和 registry 代码上线。
4. 停用旧 key 消费路径的写入。
5. 冻结 dev / test 业务写入后，从本地通过 12.10 受控 startup runner 执行 `RESET_SENSITIVE` / `RESET_AUDIT`。
6. 清理 Nacos 旧 secret document 和旧本地 key file。
7. 清理相关 Redis 缓存和临时状态。
8. 使用新 generator 生成新 key。
9. 将新 key 注入部署 secret 存储。
10. 重新录入或初始化必要 dev 数据。
11. 验证所有新写入均带新 version / 新格式。
12. 关闭旧 key 和旧格式 fallback。
13. 处理旧备份：废弃、重建，或单独归档并明确旧 key 保留策略。

### 12.5 验收标准

清空型替换完成的判定：

```text
1. sys_user_verification_credential 为空，或不存在旧 key version 记录。
2. sys_social_user 与 sys_social_provider_config 记录为无数据；如意外非零，必须阻断并单独评审。
3. 如发现孤立 social Nacos Data ID，仅另行人工确认后处理；不作为本次必过条件。
4. tenant_email_config 在 dev / test 为空。
5. sys_iam_audit_record 与 sys_iam_audit_outbox 为空。
6. sys_login_log 记录数与 runner 执行前一致。
7. 部署配置不再包含旧 material。
8. secret store 不再包含旧 material。
9. 新写入记录均使用新 keyId / keyVersion / 新格式。
10. new-only 模式下 MFA、tenant email、BFF tenant context 均可通过验收；social login 仅在后续启用时按新契约验收。
11. OSS 状态记录为“尚未进入 dev / test，无历史清理范围”。
12. 备份处理结果已记录。
```

验收报告只保存：

```text
表名
清理记录数
version 分布
Nacos Data ID 数量
执行时间
执行主体
验证结果
```

不得保存：

```text
旧 material
解密后的 TOTP secret
SMTP password
OSS AK/SK
social client secret
完整密文样例
```

### 12.6 清空型方案的收益与代价

收益：

1. 不需要实现复杂批量迁移器。
2. 不需要长期维护旧格式 decoder。
3. verification 无 version 旧密文不会进入生产。
4. keyring 可以更快收敛为 new-only。
5. 生产初始化路径更简单。

代价：

1. 用户需重新绑定 MFA。
2. dev / test tenant email 配置需要重建。
3. 如果错误清理审计或基础配置，会影响后续联调。
4. 旧备份仍可能包含旧密文，必须单独处理。

### 12.7 最终策略

由于当前尚未上生产，且已确认这些数据可以清空，生产化前采用：

```text
新 keyring + 新格式 + 清空型一次性替换
```

具体策略：

1. dev / test 重置 verification credential、tenant email 配置和审计历史；不清理 `sys_login_log`。
2. OSS 不纳入本次清空和迁移范围。
3. 生产不导入旧 dev 数据。
4. 生产首次初始化只使用新 keyring、新 key、新格式。
5. keyring 仍保留旧配置兼容代码一个短过渡期，但生产数据不依赖旧格式。
6. 完成验收后删除旧配置 fallback，或将其限制为 local-only。

这样可以将 Phase 6 从“历史数据迁移”简化为“环境清理与生产新初始化”。

### 12.8 OSS 初始化边界

OSS 尚未进入 dev / test，因此本次不存在：

```text
sys_oss_storage_config 存量清理
sealed credential 文件清理
旧 sealing key 轮换
存量 sealed ref re-seal
OSS credential 上游轮换
```

OSS 后续进入 dev / test 或生产时，必须直接满足：

1. sealing key material 通过 keyring `OSS_CREDENTIAL_SEALING` 获取。
2. sealing key 为 32-byte AES-256 material，统一 Base64。
3. sealed credential 格式从第一天就带 `keyId` 和 `keyVersion`。
4. sealed credential 使用 AES-256-GCM 和受控 AAD。
5. sealing key file 继续保留符号链接、权限和长度校验。
6. 数据库只保存 `secret_ref`，不保存 OSS AK/SK。
7. 管理接口、日志和导出不返回 OSS credential material。

这样 OSS 不需要迁移路径；它的新环境初始化即为终态契约。

### 12.9 Social login 清理边界

经人工确认，local 环境的 `sys_social_user` 和 social provider 相关配置表当前无数据。dev / test 也没有 social login 存量数据。

因此本次清空型替换不存在 social login 历史数据清理项：

| 表 / 载体 | 当前状态 | 本次处理 |
| --- | --- | --- |
| `sys_social_user` | 无数据 | 不清理 |
| `sys_social_provider_config` | 无数据 | 不清理 |
| `sys_social_provider_secret_audit` | 以当前盘点为准；如无数据则不清理 | 不纳入常规清空范围 |
| social Nacos Data ID | 无 provider 引用时不需要迁移 | 如发现孤立历史 Data ID，另行人工确认后删除 |

后续启动维护任务只需要保留只读守卫：

1. `INSPECT` 只统计 `sys_social_user`、`sys_social_provider_config`、`sys_social_provider_secret_audit`。
2. 如计数非零，任务不得自动清理 social 数据；必须返回 `BLOCKED_UNEXPECTED_DATA` 并要求单独评审。
3. 如计数为零，记录 `SKIPPED_NO_DATA`。
4. `RESET_SENSITIVE` 只处理 verification credential 和 tenant email password，不包含 social SQL。
5. social login 后续启用时，provider secret、subject HMAC 和 binding 数据直接使用新 keyring、新 keyVersion 和新格式初始化。

### 12.10 受控 startup runner

清空动作由开发者本机启动的受控 runner 连接 dev / test 数据库执行，不提供常规前端菜单，也不提供可被普通运维误触的 HTTP 接口。它只用于生产化前收敛，不是运行期维护功能，也不部署到服务器环境。

#### 12.10.1 执行入口与保护

配置只允许通过本地启动参数、本地 owner-only 配置或 IDE run configuration 注入：

```yaml
apollo:
  security:
    keyring:
      cleanup:
        action: NONE                  # NONE / INSPECT / RESET_SENSITIVE / RESET_AUDIT
        runner-origin: LOCAL          # 只允许 LOCAL
        target-environment: DEV       # 只允许 DEV / TEST
        execute: false
        confirmation-phrase: ""
        execution-id: ""
        expected-database-hosts: []   # 精确 host / database 标识，不含凭据
```

硬性约束：

1. cleanup bean 只随本地 profile 注册；dev / test / prod 服务部署模板不得携带 `execute=true` 或 `RESET_*`。
2. 默认 `action=NONE`、`execute=false`。
3. `runner-origin` 不是 `LOCAL`，或 `target-environment` 不是 `DEV` / `TEST` 时直接 fail-closed。
4. 数据源 host / database 与显式 `expected-database-hosts` 不匹配时 fail-closed；禁止只依赖 profile 名称判断环境。
5. `execute=true` 必须同时提供：
   - `confirmation-phrase=RESET_KEYRING_PROTECTED_DATA`
   - 非空且当次唯一的 `execution-id`
6. 不设置 `execute=true` 时，`INSPECT` / `RESET_*` 只输出计划，不执行 DML。
7. 不提供 HTTP / Admin API 入口；后续如确需控制台，必须单独做授权、二次确认、审计和环境守卫评审。
8. runner 不自动修改 Nacos 和 Redis；外部载体清理由运行手册单独执行并记录。
9. reset 执行前必须获得独立的分布式锁或数据库 advisory lock；锁未获得时立即返回 `BLOCKED_EXECUTION_IN_PROGRESS`。
10. 同一 `execution-id` 必须有已完成标记；本地进程重启或开发者重复启动时不得重复执行同一 reset。
11. 完成标记不得写入目标业务表，也不得复用将被清空的 audit 表。推荐使用本机 owner-only marker file，文件内容只保存 execution-id、目标环境、目标数据库标识和时间；没有标记时，重复启动只允许 `INSPECT`，不得排队执行 DELETE。
12. 本地 runner 只允许访问显式登记的目标 dev / test datasource；不得配置生产 credential、生产 Bastion 转发或可路由到生产的 datasource。

#### 12.10.2 action 语义

| action | 行为 |
| --- | --- |
| `NONE` | 不统计、不清理，仅在 debug 级别说明关闭 |
| `INSPECT` | 只统计目标表数量、可识别 version 分布和外部载体引用；不执行 DML |
| `RESET_SENSITIVE` | 清空 verification credential；清空 dev / test `tenant_email_config` |
| `RESET_AUDIT` | 清空 `sys_iam_audit_record`、`sys_iam_audit_outbox`；绝不触碰 `sys_login_log` |

`RESET_SENSITIVE` 与 `RESET_AUDIT` 可分两次发布执行，降低单次影响；不允许一个未定义的 `RESET_ALL` 隐式扩大范围。

#### 12.10.3 预检查与阻断条件

执行任何 reset 前必须通过预检查；任一条件不满足则返回 `BLOCKED_*` 并停止：

1. 环境 / 来源 / 目标数据库守卫失败：`BLOCKED_ENVIRONMENT`。
2. 配置缺失 / confirmation phrase 不匹配 / execution-id 为空或重复：`BLOCKED_CONFIRMATION`。
3. 目标表不存在或多于预期：`BLOCKED_SCHEMA`。
4. `sys_social_user`、`sys_social_provider_config` 或 `sys_social_provider_secret_audit` 意外非零：`BLOCKED_UNEXPECTED_DATA`。
5. 发现非零 OSS sealed reference：`BLOCKED_UNEXPECTED_DATA`。
6. 应用健康检查、外部业务写入或后台任务未满足冻结条件：`BLOCKED_ACTIVE_WRITES`。
7. dry-run 结果中包含不在白名单内的表或字段：`BLOCKED_SCOPE`。
8. audit outbox dispatcher / archive consumer 仍在运行：`BLOCKED_ACTIVE_WRITES`。

runner 只允许操作白名单：

```text
DELETE FROM sys_user_verification_credential;
DELETE FROM tenant_email_config;
DELETE FROM sys_iam_audit_record;
DELETE FROM sys_iam_audit_outbox;
```

不允许通过配置把清理目标扩展到白名单之外，也不允许同一 runner 提供敏感字段更新和整行删除两种可切换语义。

#### 12.10.4 执行与结果

1. 使用独立事务或逐表受控事务；失败时停止后续 action，不继续扩大清理。
2. 每个表清理前后记录 count；输出只包含表名、影响行数、剩余行数、version 分布和错误分类。
3. 不输出旧密文、解密值、material、完整 WHERE 样例或个人敏感数据。
4. 输出 `execution-id`、runner origin、target environment、目标数据库标识、action、dry-run 标记、开始 / 结束时间、结果 `SUCCESS / DRY_RUN / BLOCKED_* / FAILED`。
5. 失败必须显式告警并要求人工复核；不允许自动重试 reset。
6. 执行完成后再次运行 `INSPECT`，确认目标状态和 `sys_login_log` 未变化。
7. 执行结果标记必须与业务数据事务一起提交；若无法保证原子性，必须先生成 pending 标记，恢复后要求人工确认，不得自动重放 DELETE。

#### 12.10.5 退役

生产化验收完成后：

1. 删除或禁用 `RESET_SENSITIVE` / `RESET_AUDIT` 分支。
2. 确认 dev / test / prod 部署模板不含 cleanup 配置。
3. 至少保留 `INSPECT` 只读守卫，用于发现 social、OSS 或目标表的意外数据。
4. 运行手册归档 execution-id 和前后 count 报告。

### 12.11 备份与旧 key 保留策略

主库清空后，历史备份仍可能包含旧密文：

1. 如果备份不需要继续恢复，标记为 obsolete，并按备份保留策略到期销毁。
2. 如果备份必须短期可恢复，旧 key 不能立即销毁；将其移入 `READ_ONLY` / 离线归档，并记录“仅为备份恢复保留，不服务在线读”。
3. 备份恢复演练只能恢复到隔离环境；禁止把恢复数据直接导入 new-only 环境。
4. 恢复数据如需继续使用，必须先重新执行受控清空或重建，不得让旧格式进入新环境。
