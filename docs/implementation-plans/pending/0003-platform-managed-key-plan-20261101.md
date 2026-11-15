# 平台级密钥管理（内部消费）设计方案

> pending 编号 **0003**（原编号 052；2026-11-15 pending 重排 0009 → 0003）。

- 日期：2026-11-01（一版：统一密钥/凭据注册表；二版误偏 API Key 发放；三版按用户澄清回到「服务本系统」）
- 状态：设计定稿待评审，未实施
- 作用域：**仅平台级**（全局，不按租户分区）
- 管理对象：**平台托管密钥**——`keyId`（逻辑标识）+ 真实密钥材料 + 名称 + 创建时间 + 最近使用时间；**真实 Key 只提供下载入口，页面不内联展示**
- 消费方：**spark-iam-server 自身模块**（加密、签名、出站集成），不是发给外部调用方的接入凭据
- 与现有机制关系：**并存 + 分阶段迁移**；不改造 OAuth 客户端密钥、社交密钥、IAM 签名密钥
- 跨仓库影响：`spark-iam-server`（领域、存储、API、运行期解析）、`spark-user-web`（平台管理端页面）；不改 `spark-iam` 框架
- 明确排除：数据保护密钥、IAM/OAuth 签名密钥、租户级密钥、对外 API Key 发放（入站认证）

> **现状校准（2026-11-15，对照最新实现）**
>
> 1. **包根**：056 改名后 §4.1 的 bounded context 包根为 `com.github.sparkzxl.oauth.keymanagement`（原稿 `org.apollo.oauth.keymanagement` 已同步替换）。
> 2. **分裂清单新增实证（058 落地后）**：以下 2026-11-05 起存在的平台级成对内部凭据均散落 env/Nacos、无统一注册表——interaction-completion 共享 token（两侧 env 配对、缺失启动 fail-closed）、sensitive-operation `context-invalidations` subject token、certification-gate serviceToken 配对。实施冻结用途清单时纳入候选迁移盘点；不影响本方案「仅平台级、信封加密」的裁决。
> 3. **051 场景基数**：A-07 后敏感操作注册表 21→27 场景，G5「新增 4 个场景」自 27 起编。
> 4. **SQL 交付形态**：按现行 `scripts/sql/v2/{mysql,postgresql}` 双方言约定（增量已至 0012，本方案新表从 v2/0013 起）；Kingbase 走 PG 兼容线，§2 G6 三库兼容目标不变。
> 5. **keyring 断言**：`SecurityKeyPurpose.values().length` 7→8 与 `security-materials-runbook.md`「七用途→八用途」的同步要求仍然有效（当前源码仍为 7 用途）。

---

## 1. 背景与动机

本系统有多处"平台自己要用一把密钥/凭据"的场景，但管理方式是分裂的：

| 场景 | 现状 | 问题 |
|---|---|---|
| 平台调用第三方（集成令牌、OSS 凭据） | 配置表字段 / Nacos / 环境变量 | 无统一入口、无版本、无法自助轮换 |
| 平台对外签名（回调签名等） | 散落或临时生成 | 无法审计、无法吊销 |
| 平台自用加解密材料 | keyring 7 用途（挂载文件） | 新增用途要改代码 + 配材料 + 重启，管理端不可见 |
| 数据保护 / IAM 签名密钥 | 已有专属体系 | **本方案不碰** |

真实诉求不是"对外发 API Key"，而是：**平台管理员能在管理端看到平台自己在用哪些密钥、什么时候用过、能不能轮换**，同时业务模块能通过统一端口取用。展示形态参考 API Key（keyId + 名称 + 创建时间 + 最近使用），但密钥材料必须可被系统解密使用，因此采用**信封加密存储 + 版本化**，不是哈希校验模型。

## 2. 目标与非目标

**目标**

- G1 平台管理员在 `spark-user-web` 自助创建/轮换/禁用/吊销平台密钥；列表可见 `keyId`、名称、密钥末 4 位、创建时间、**最近使用时间**、状态；真实 Key 通过**下载入口**获取，不在页面内联展示。
- G2 同时支持两类来源：`GENERATED`（系统按用途生成随机材料）与 `PROVIDED`（人工录入第三方凭据）。
- G3 业务模块通过统一端口 `ManagedKeyResolver` 取用材料；取用成功即更新 `last_used_at`（节流），失败一律 fail-closed。
- G4 密钥材料以 keyring 主密钥做信封加密落库；版本化支持"新写入用新版本、旧版本继续可读"，保证存量数据可解密。
- G5 全链路审计 + 敏感操作二次验证（新增 4 个场景，纳入 051 注册表）。
- G6 三库兼容：MySQL 5.7 / KingbaseES / H2。

**非目标**

- 不做对外 API Key 发放与入站认证（没有 `Authorization: ApiKey ...` 过滤器，不服务第三方调用方）。
- 不做数据保护密钥与 IAM 签名密钥的托管/迁移。
- 不做租户级密钥（表结构无 `tenant_id`）。
- 不接入外部 KMS/HSM；主密钥继续由 `security-crypto` keyring 挂载材料承担。
- 不做定时自动轮换（首版手动轮换 + 到期提醒）。
- 首版不做 scope/权限细分（密钥按用途绑定，取用方由代码决定，不给调用方动态授权）。

## 3. 口径裁决

| 议题 | 裁决 |
|---|---|
| 服务对象 | 本系统自身模块（内部消费），不对外发凭据 |
| 管理对象 | 平台托管密钥（GENERATED + PROVIDED） |
| 作用域 | 仅平台级 |
| 展示形态 | 参考 API Key：keyId、名称、创建时间、最近使用、末 4 位；真实 Key 只给下载入口 |
| 存储 | 信封加密（可解密），不是哈希校验 |
| 与现有机制 | 并存；keyring 用途按阶段迁入 |

## 4. 总体设计

### 4.1 分层与包结构

新增 bounded context `com.github.sparkzxl.oauth.keymanagement`（位于 `authorization-server`，随主应用扫描），沿用本仓 DDD 三层约定：

```text
authorization-server/src/main/java/com/github/sparkzxl/oauth/keymanagement/
├── application/
│   ├── model/        # 命令、视图、用途描述符、解析结果
│   ├── port/         # ManagedKeyResolver（业务模块取用）、ManagedKeyDataCipher（对 keyring）
│   └── service/      # 创建/轮换/禁用/吊销/解析编排
├── domain/
│   ├── model/        # ManagedKey 聚合、ManagedKeyVersion、ManagedKeyPurpose、状态机
│   └── repository/   # 聚合与版本仓储接口
├── infrastructure/
│   ├── adapter/      # keyring 信封加解密适配、解析缓存、last_used_at 节流
│   ├── entity/       # MyBatis-Plus 实体
│   ├── mapper/       # Mapper（@InterceptorIgnore(tenantLine = "true")）
│   └── repository/   # 仓储实现
└── interfaces/
    └── ManagedKeyController
```

对 `security-crypto` 只做两处加法，不改既有 7 个用途：

1. `SecurityKeyPurpose` 新增 `MANAGED_KEY_DATA_ENCRYPTION(AES_256_GCM)`；
2. `api/` 新增 `ManagedKeyDataCipher`（`seal / unseal / writeVersion`），由 `SecurityKeyringConfiguration` 按既有 `PurposeAesService` 模式装配。

> 影响面：`RuntimeSecurityKeyRegistryTest` 的 `assertEquals(7, SecurityKeyPurpose.values().length)` 需改为 8；`docs/deploy/security-materials-runbook.md` 的「七个用途」同步为八个。

### 4.2 领域模型

**聚合根 `ManagedKey`**

| 字段 | 说明 |
|---|---|
| `keyId` | 逻辑标识，`mk_` + 32 位小写十六进制；业务模块与页面都用它引用 |
| `name` | 展示名，平台内唯一 |
| `purpose` | 用途枚举，决定来源、算法、轮换策略 |
| `origin` | `GENERATED` / `PROVIDED` |
| `algorithm` | `AES_256_GCM` / `HMAC_SHA_256` / `OPAQUE` / `JSON_DOCUMENT` |
| `status` | `ACTIVE` / `DISABLED` / `REVOKED`（`EXPIRED` 为派生展示态） |
| `activeVersion` | 当前写入版本 |
| `lastUsedAt` | 最近一次被业务模块取用的时间；从未使用为 `NULL` |
| `lastUsedBy` | 最近取用方标识（模块名/用途调用方，便于定位） |
| `expiresAt` | 可选；到期后取用失败 |
| `description`、`createdBy/At`、`updatedAt`、`lockVersion` | 元数据与乐观锁 |

**版本实体 `ManagedKeyVersion`**

| 字段 | 说明 |
|---|---|
| `keyId` + `version` | 联合唯一 |
| `status` | `ACTIVE`（写）/ `RETIRING`（只读）/ `DISABLED` / `REVOKED` |
| `ciphertext` | keyring 信封密文；任何响应与日志不得出现 |
| `maskedHint` | 明文末 4 位，仅用于识别 |
| `fingerprint` | `HMAC-SHA256(主密钥, 明文)`，用于一致性核验，不可逆 |
| `retiredAt`、`expiresAt`、`createdBy`、`createdAt` | 生命周期 |

**状态机**

```text
Key:      ACTIVE ──disable──> DISABLED ──enable──> ACTIVE
             └──────revoke───────────────────────> REVOKED（终态）

Version:  ACTIVE ──rotate────────> RETIRING ──按用途策略──> DISABLED
             └────revoke──────────────────────────────────> REVOKED（终态）
```

规则：

- 同一 `keyId` 同时最多一个 `ACTIVE` 版本；写路径只认 `activeVersion`。
- 轮换 = 新增版本（`ACTIVE`）+ 旧 `ACTIVE` 转 `RETIRING`，同事务 CAS 更新 `activeVersion`。
- `RETIRING` 的退场策略由用途声明：
  - `READ_ONLY_UNTIL_RETIRED`：长期只读，直到管理员显式禁用（用于加密类材料，存量密文仍要能解）；
  - `GRACE_THEN_DISABLE`：宽限期（默认 24h）后按查询时判定失效（用于令牌/凭据类）。
- `REVOKED` 不可恢复；`DISABLED` 可恢复但取用一律失败关闭。

### 4.3 用途目录（首版）

| purpose | origin | algorithm | 轮换策略 | 系统内消费方 |
|---|---|---|---|---|
| `GENERIC_AES_256` | GENERATED | AES_256_GCM | READ_ONLY_UNTIL_RETIRED | 平台自定义加密 |
| `GENERIC_HMAC_256` | GENERATED | HMAC_SHA_256 | READ_ONLY_UNTIL_RETIRED | 平台自定义摘要/签名 |
| `OUTBOUND_WEBHOOK_SIGNING` | GENERATED | HMAC_SHA_256 | GRACE_THEN_DISABLE | 平台出站回调签名 |
| `PLATFORM_INTEGRATION_TOKEN` | PROVIDED | OPAQUE | GRACE_THEN_DISABLE | 平台调用第三方 |
| `OSS_CREDENTIAL_SET` | PROVIDED | JSON_DOCUMENT | GRACE_THEN_DISABLE | 平台 OSS 凭据（迁移候选） |

扩展规则：新增用途只加枚举与用途描述符（含算法、来源、轮换策略、校验规则），不改表结构；前端通过 `GET /purposes` 动态渲染。

### 4.4 存储设计

三张表，平台级、无 `tenant_id`，Mapper 统一 `@InterceptorIgnore(tenantLine = "true")`：

```sql
CREATE TABLE sys_managed_key (
  id             BIGINT       NOT NULL COMMENT '主键（ASSIGN_ID）',
  key_id         VARCHAR(64)  NOT NULL COMMENT '逻辑标识 mk_xxx',
  name           VARCHAR(128) NOT NULL COMMENT '名称',
  purpose        VARCHAR(64)  NOT NULL COMMENT '用途',
  origin         VARCHAR(16)  NOT NULL COMMENT 'GENERATED/PROVIDED',
  algorithm      VARCHAR(32)  NOT NULL COMMENT 'AES_256_GCM/HMAC_SHA_256/OPAQUE/JSON_DOCUMENT',
  status         VARCHAR(16)  NOT NULL COMMENT 'ACTIVE/DISABLED/REVOKED（EXPIRED 为派生展示态）',
  active_version INT          NOT NULL COMMENT '当前写入版本',
  description    VARCHAR(512)          DEFAULT NULL,
  expires_at     DATETIME              DEFAULT NULL,
  last_used_at   DATETIME              DEFAULT NULL COMMENT '最近一次被业务模块取用',
  last_used_by   VARCHAR(128)          DEFAULT NULL COMMENT '最近取用方标识',
  created_by     VARCHAR(64)           DEFAULT NULL,
  updated_by     VARCHAR(64)           DEFAULT NULL,
  created_at     DATETIME     NOT NULL,
  updated_at     DATETIME     NOT NULL,
  lock_version   INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_managed_key_id (key_id),
  UNIQUE KEY uk_managed_key_name (name),
  KEY idx_managed_key_purpose (purpose, status)
) COMMENT='平台级托管密钥';

CREATE TABLE sys_managed_key_version (
  id          BIGINT      NOT NULL,
  key_id      VARCHAR(64) NOT NULL,
  version     INT         NOT NULL,
  status      VARCHAR(16) NOT NULL COMMENT 'ACTIVE/RETIRING/DISABLED/REVOKED',
  ciphertext  TEXT        NOT NULL COMMENT 'keyring 信封密文',
  masked_hint VARCHAR(16)          DEFAULT NULL COMMENT '明文末 4 位',
  fingerprint VARCHAR(128) NOT NULL COMMENT 'HMAC(主密钥, 明文)',
  retired_at  DATETIME             DEFAULT NULL,
  expires_at  DATETIME             DEFAULT NULL,
  created_by  VARCHAR(64)          DEFAULT NULL,
  created_at  DATETIME    NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_managed_key_version (key_id, version)
) COMMENT='平台级托管密钥版本';

CREATE TABLE sys_managed_key_audit (
  id             BIGINT      NOT NULL,
  key_id         VARCHAR(64) NOT NULL,
  version        INT                  DEFAULT NULL,
  operation      VARCHAR(24) NOT NULL COMMENT 'CREATE/ROTATE/DOWNLOAD/DISABLE/ENABLE/REVOKE',
  operator_id    VARCHAR(64)          DEFAULT NULL,
  operator_name  VARCHAR(128)         DEFAULT NULL,
  reason_code    VARCHAR(64)          DEFAULT NULL,
  result_code    VARCHAR(32) NOT NULL,
  correlation_id VARCHAR(64)          DEFAULT NULL,
  created_at     DATETIME    NOT NULL,
  PRIMARY KEY (id),
  KEY idx_managed_key_audit_key (key_id, created_at)
) COMMENT='平台级托管密钥操作审计';
```

说明：

- 审计表只存操作事实，永不存明文、密文或材料引用。
- `last_used_at / last_used_by` 的条件更新（节流 60s，避免每次取用都写库）：

```sql
UPDATE sys_managed_key
   SET last_used_at = #{now}, last_used_by = #{consumer}, updated_at = #{now}
 WHERE key_id = #{keyId}
   AND (last_used_at IS NULL OR last_used_at < #{threshold})
```

- 三库兼容：不使用 `ON UPDATE CURRENT_TIMESTAMP`、JSON 类型或方言函数。

### 4.5 加密与主密钥

- **主密钥**：keyring 新增用途 `MANAGED_KEY_DATA_ENCRYPTION`（AES-256-GCM），材料仍由挂载文件/环境变量提供，沿用 `security-materials-runbook.md` 的交付与备份流程。
- **信封加密**：`ciphertext = PurposeAes.encrypt(plaintext)`，AAD 绑定 `keyId|version|purpose|algorithm`（复用 keyring 既有 recordType 机制），用途或版本被篡改时解密失败。
- **生成规则**：`GENERATED` 用 `SecureRandom` 按用途长度生成（默认 32 字节），Base64Url 无填充；`PROVIDED` 按用途校验长度/JSON 结构。
- **指纹**：`fingerprint = HMAC-SHA256(主密钥, 明文)`，用于一致性核验，避免库内出现可离线爆破的裸哈希。
- **失败关闭**：主密钥缺失、密文损坏、AAD 不符、状态非可用、版本过期，一律抛 `ManagedKeyUnavailableException`，不得回退明文或旧文件。
- **明文边界**：明文不进入创建/轮换的 JSON 响应，只通过一次性下载凭证换取文件；DTO 中无 `ciphertext`；日志、审计、异常统一脱敏。

### 4.5.1 主密钥装载策略（keyring 启动装载分析）

**现状（`security-crypto` 源码事实）**

> 边界先说明：keyring 的输入始终是**材料文件**（`file:` 绝对路径，另支持 `env:`/`property:`），本方案不把 keyring 改成数据库材料源。托管密钥的密文在数据库，主密钥仍然是文件材料——这是"文件 KEK + 库内 DEK"的信封模型。

| 环节 | 行为 |
|---|---|
| 启动期 | `RuntimeSecurityKeyRegistry` 构造时做配置结构校验（`failFast` 必须为 true，否则构造失败）；只有 `apollo.security.keyring.validate-on-startup=true` 时才逐用途 `load(readVersions)`；默认 **false** |
| 材料解析 | 首次 `requireForWrite/requireForRead` 时由 `SecurityKeyMaterialRefResolver` 读 `env:` / `property:` / `file:`，校验 Base64、32 字节、权限、属主、拒绝软链与相对路径 |
| 缓存 | 解析后按 `entry + version` 永久缓存，**无 TTL、无热刷新**；材料文件变更必须重启 |
| `required` 标志 | 只影响"加载某用途时，其他用途材料缺失是否必须报错"，不是启动开关 |

**结论：不要求启动时装载，推荐「懒加载 + 非致命启动探针」**

1. 全局 `validate-on-startup` 保持 `false`：置 true 会让每个实例启动即依赖全部 8 个材料文件（含本地/测试），单节点挂载异常会直接拖垮整个认证服务；滚动发布也会被放大成"缺一个文件全站不可用"。
2. 对 `MANAGED_KEY_DATA_ENCRYPTION` 增加**非致命探针**：`ApplicationReadyEvent` 时调用一次 `writeVersion()`（即解析 ACTIVE 材料），失败只记 ERROR 并把自定义 `HealthIndicator` 置 `DOWN`（readiness 摘流），**不退出进程**。理由：主密钥缺失不影响登录/OAuth 主链路，直接 crash 会把可用性风险放大。
3. 首次创建/解析的延迟可接受：这两个操作都是低频管理/取用动作，文件读取开销在毫秒级。
4. 旧 7 个用途行为不变，不因本方案改变启动契约。

**主密钥轮换注意**

- keyring 缓存不刷新 → 主密钥换版本必须**滚动重启**；
- 托管密钥密文要用新主密钥**重新封装**（批量 re-seal），旧版本主密钥继续留在 `readVersions` 直到重封装完成；
- 该流程写入 `docs/deploy/security-materials-runbook.md`，与现有 keyring 轮换 SOP 合并。

**配置示意**

```yaml
apollo:
  security:
    keyring:
      validate-on-startup: false        # 全局保持懒加载
      keys:
        managed-key-data:
          purpose: MANAGED_KEY_DATA_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: file:/run/secrets/managed-key-data.key
```

### 4.6 运行期解析（本系统消费）

```java
public interface ManagedKeyResolver {
    ManagedKeyMaterial resolveActive(String keyId, String consumer);
    ManagedKeyMaterial resolveVersion(String keyId, int version, String consumer);
    ManagedKeyMaterial resolveActiveByPurpose(ManagedKeyPurpose purpose, String name, String consumer);
}
```

- `consumer` 是取用方标识（模块名，如 `oss-storage`、`webhook-publisher`），写入 `last_used_by`，用于回答"这把 key 谁在用"。
- 返回的 `ManagedKeyMaterial` 暴露 `material()`、`purpose()`、`algorithm()`、`version()`，不暴露 ciphertext/主密钥。
- 取用成功：异步或条件更新 `last_used_at / last_used_by`（60s 节流）。
- 缓存：进程内快照，TTL 30s；写操作后本实例立即刷新；多实例最大陈旧窗口 = TTL，轮换宽限需 ≥ 10 × TTL。
- 失败语义：`DISABLED` / `REVOKED` / 过期 / 版本不存在 → 异常；不存在时**不回退**到 keyring 文件或其他配置，避免静默降级。
- 既有 7 个 keyring 用途在迁移前继续走 `security-crypto` 原 API，不受本方案影响。

### 4.7 管理端 API 契约

统一前缀 `/admin/platform/managed-keys`，除创建/轮换返回下载凭证外，只返回元数据：

| 方法 | 路径 | 说明 | 敏感操作 |
|---|---|---|---|
| GET | `/purposes` | 用途目录（来源/算法/轮换策略/校验规则/是否允许事后下载） | - |
| GET | `` | 分页列表（purpose、status、关键字） | - |
| GET | `/{keyId}` | 详情 + 版本列表（无密文、无明文） | - |
| POST | `` | 创建；响应返回 `downloadToken`（一次性，10 分钟有效），**不含明文** | `MANAGED_KEY_CREATE` |
| POST | `/{keyId}/rotate` | 轮换；响应返回新版本 `downloadToken`，不含明文 | `MANAGED_KEY_ROTATE` |
| POST | `/{keyId}/versions/{version}/download-tickets` | 申请事后下载凭证（仅 `PROVIDED` 用途允许） | `MANAGED_KEY_DOWNLOAD` |
| GET | `/{keyId}/versions/{version}/download?token=...` | 用一次性凭证下载密钥文件；凭证消费即失效 | -（凭证已在申请时守卫） |
| POST | `/{keyId}/disable` | 禁用（可恢复，取用立即失败） | `MANAGED_KEY_DISABLE` |
| POST | `/{keyId}/enable` | 启用 | `MANAGED_KEY_DISABLE`（同场景） |
| POST | `/{keyId}/revoke` | 紧急吊销（终态，需原因码） | `MANAGED_KEY_REVOKE` |

约定：

- `keyId` 服务端生成，不接受客户端指定；`name` 平台内唯一。
- **真实 Key 只走下载**：创建/轮换响应只返回下载凭证，页面不内联展示明文；凭证一次性、绑定操作者 + keyId + version、10 分钟过期。
- 下载文件为 JSON 附件（`Content-Disposition: attachment`，`Cache-Control: no-store`）：

```json
{
  "keyId": "mk_...",
  "name": "OSS 平台凭据",
  "purpose": "OSS_CREDENTIAL_SET",
  "version": 2,
  "secret": "<真实密钥>",
  "createdAt": "2026-11-01T10:00:00"
}
```

- `GENERATED` 只允许创建/轮换当次下载（错过就轮换）；`PROVIDED` 允许事后通过 `download-tickets` 受控下载。
- 每次下载写 `DOWNLOAD` 审计（keyId、version、操作者、结果），下载内容不落日志。
- 创建/轮换/吊销必须带 `reasonCode`，与敏感操作 `hashParams` 一致。
- 所有查询不带租户条件，也不读取租户上下文。

### 4.8 敏感操作与审计

新增 4 个场景（后端 `SensitiveOperationType` + 前端 `SENSITIVE_OPERATION_SCENES` + `SensitiveOperationP0GuardCoverageTest` 覆盖）：

| 场景 | 强度 | 理由 |
|---|---|---|
| `MANAGED_KEY_CREATE` | Tier-2 | 生成并一次性下发材料 |
| `MANAGED_KEY_ROTATE` | Tier-2 | 同上，且影响在途消费方 |
| `MANAGED_KEY_DOWNLOAD` | Tier-2 | 已存储材料的受控下载 |
| `MANAGED_KEY_REVOKE` | Tier-1 | 不可恢复的紧急吊销，与签名密钥吊销同级 |
| `MANAGED_KEY_DISABLE` | Tier-2 | 影响系统可用性，可恢复 |

审计双层：

1. `sys_managed_key_audit` 记录密钥域事实（操作、版本、原因码、结果、操作者）；
2. 051 既有 `SecurityAuditOutbox` 记录挑战/验证/执行事件，通过 `keyId + correlationId` 关联。

取用侧不逐次写审计（量大），只在解析失败时按 keyId 限流记 WARN，并保留 `last_used_*` 作为使用事实。

### 4.9 前端设计（spark-user-web）

| 项 | 落位 |
|---|---|
| 路由 | `src/router/modules/platform-management.ts` 新增子路由 `managed-keys`，`name: PlatformManagedKeys`，`roles: ['admin']`，locale `menu.platform_management.managed_keys` |
| 页面 | `src/views/platform-management/config/managed-key/index.vue` |
| API | `src/api/managed-key.ts`（`/admin/**`，由统一请求层改写到 `/bff/admin/**`） |
| 类型 | `src/types/api.ts` 追加 `ManagedKeyRecord / ManagedKeyVersion / ManagedKeyPurposeDescriptor` |
| 菜单文案 | `src/locale/zh-CN/router.ts`、`en-US/router.ts` |
| 二次验证 | 复用 `useMfaAction().runWithMfa({ scene, operationReference: keyId, params })` |

列表列（覆盖用户要求）：

`名称 | Key ID（可复制） | 密钥（••••末4位） | 用途 | 创建时间 | 最近使用 | 状态 | 操作`

页面交互：

- 创建弹窗：名称、用途（来源/算法联动）、描述、到期时间、原因码 → MFA → 成功弹窗只提供**「下载密钥」按钮**（不内联展示明文），并提示下载凭证 10 分钟内有效、过期需轮换。
- 轮换：确认弹窗展示轮换策略（宽限 24h 或长期只读）→ MFA → 成功弹窗提供新版本下载按钮。
- 下载：点击后浏览器直接下载 JSON 文件（`Content-Disposition: attachment`），页面不渲染明文；成功后提示"已下载，请妥善保管"。
- 事后下载：`PROVIDED` 用途在详情抽屉提供"下载"操作，走 MFA 后申请凭证并下载；`GENERATED` 用途不提供，提示"仅创建/轮换时可下载"。
- 禁用/启用：二次确认；吊销：输入原因码 + 二次确认，`REVOKED` 行只读。
- 详情抽屉：版本列表（版本、状态、末 4 位、创建/退役时间、最近使用），不展示密文。
- 列表支持按名称/Key ID 搜索、按用途/状态筛选；"最近使用"为空显示"从未使用"。

## 5. 迁移路线

| 阶段 | 范围 | 退出条件 |
|---|---|---|
| M1 | 领域/存储/API/解析端口/缓存 + 主密钥用途 + 首批用途 + 平台页面 | 创建→取用→轮换→存量版本可读→禁用→取用失败 全链路通过；三库 DDL 可执行 |
| M2 | 凭据类用途（`OSS_CREDENTIAL_SET` 等 JSON 文档）+ 受控下载 + 监控（即将到期、解析失败率） | 管理员可自助完成凭据录入与轮换；审计可检索 |
| M3 | keyring 用途按阶段迁入（先评估 `OSS_CREDENTIAL_SEALING`、`TENANT_EMAIL_PASSWORD_ENCRYPTION` 等平台级材料） | 每个迁移项单独方案与回滚路径，不做一次性切换 |

迁移原则：

- 以「用途」为边界，同一用途不得同时存在两套事实源；
- 新写入走注册表、旧数据只读兼容、确认无读流量后下线旧路径；
- 每个迁移项必须有回滚开关与数据一致性核对脚本。

## 6. 安全要求

1. 明文只出现在下载文件中（`Content-Disposition: attachment` + `Cache-Control: no-store`），不进日志、审计、异常、监控标签。
2. 传输只走 HTTPS；密钥值不进 URL、query。
3. 库内只有信封密文与 HMAC 指纹；备份泄露不直接暴露材料。
4. 主密钥丢失 = 托管材料不可恢复：材料备份、双人保管、恢复演练纳入 keyring 既有 runbook。
5. 禁用/吊销生效窗口 ≤ 缓存 TTL（30s）；SOP 写明该窗口。
6. 平台级表不参与租户拦截器；任何查询不得拼接租户条件。
7. 操作审计不可变（只插入），保留周期与 `sys_operate_log` 一致。

## 7. 失败矩阵

| 场景 | 行为 |
|---|---|
| 主密钥缺失 / 版本不在 readVersions | 启动或首次使用失败关闭；不降级 |
| 密文被篡改 / AAD 不符 | 解密失败，抛 `ManagedKeyUnavailableException`，记录原因码 |
| key `DISABLED` / `REVOKED` | 取用失败；错误码区分 |
| 版本 `RETIRING` 且策略为 `GRACE_THEN_DISABLE` 已过宽限 | 取用失败（查询时判定） |
| 并发轮换 | `activeVersion` CAS 失败 → 业务错误，提示刷新 |
| 并发创建同名 key | 唯一键冲突 → 业务错误，不覆盖 |
| 下载凭证过期 / 已消费 / 与 keyId 不匹配 | 403 + 稳定错误码；不返回文件 |
| `GENERATED` 用途申请事后下载 | 403 + 稳定错误码，提示轮换 |
| 主密钥缺失 / 不可读 | 启动探针置 `Health DOWN`（readiness 摘流），进程不退出；创建与解析失败关闭 |
| 敏感操作证据缺失/重放 | 沿用 051：403 `SENSITIVE_OPERATION_REQUIRED` |

## 8. 实施拆分与验收

**后端**

- 领域单测：状态机、用途约束、AAD 绑定、指纹、fail-closed、轮换策略判定。
- 仓储集成：H2 全链路；MySQL 5.7 与 KingbaseES 各跑一次 DDL + 创建/取用/轮换/禁用。
- 架构门禁：`keymanagement` 不得依赖 `administration`/`iam` 业务包；`ManagedKeyView` 断言无 `ciphertext`/明文字段。
- 守卫覆盖：5 个新场景纳入 `SensitiveOperationP0GuardCoverageTest`，直打端点必须 403。
- 主密钥探针：材料缺失时应用能正常启动，但 `managedKey` Health 为 `DOWN`；材料就绪后 Health 恢复（允许重启后恢复，首版不做热刷新）。

**前端**

- API/类型单测；`useMfaAction` 场景常量与后端一致性断言。
- 手工 E2E：创建 → 一次性展示 → 列表脱敏 → 轮换 → 旧版本可读 → 禁用 → 取用失败 → 吊销。

**真机**

- 管理端完成一次 GENERATED 与一次 PROVIDED 的创建/轮换；消费方（试点模块）取到新版本并刷新 `last_used_at`。
- 禁用后取用失败；多实例缓存陈旧窗口符合预期。

## 9. 风险

| 风险 | 处置 |
|---|---|
| 主密钥不可用导致全部托管材料不可解 | 复用 keyring 备份/恢复 runbook；上线前恢复演练 |
| 多实例缓存窗口导致禁用不即时 | TTL 30s；SOP 明确；紧急场景先吊销再排查 |
| 管理员误吊销/误禁用 | 二次确认 + 原因码 + 审计；`REVOKED` 不可恢复需重建 |
| 前端一次性明文被浏览器缓存 | 弹窗关闭即清空内存；禁止写入 localStorage/URL |
| 范围蔓延到对外 API Key 或租户级 | 本方案明确非目标；相关需求另立专项 |
| 新增 keyring 用途影响既有断言 | 同步修改 `RuntimeSecurityKeyRegistryTest` 与材料 runbook 的「七用途」表述 |

## 10. 未决点（默认已定，可翻转）

| 编号 | 议题 | 默认 |
|---|---|---|
| D1 | 解析缓存 TTL | 30s，写后本实例立即刷新 |
| D2 | 凭据类轮换宽限 | 24h |
| D3 | GENERATED 是否允许事后下载 | 否，只能创建/轮换当次下载；PROVIDED 允许受控下载 |
| D4 | 同一用途是否允许多个 key 条目 | 允许（按 `name` 区分），每个 `keyId` 同时仅一个 ACTIVE 版本 |
| D5 | 是否引入调度器做宽限/到期清理 | 否，查询时判定 |
| D6 | 主密钥是否外置 KMS | 否，沿用 keyring 挂载材料 |
| D7 | 是否提供对外 API Key 入站认证 | 否，本方案只服务系统内部消费 |

---

## 附：与 051 的衔接

新增 5 个敏感操作场景后需同步：后端 `SensitiveOperationType`、前端 `SENSITIVE_OPERATION_SCENES`、`SensitiveOperationP0GuardCoverageTest` 端点覆盖、051 文档 §6 接入清单与场景数量表述。
