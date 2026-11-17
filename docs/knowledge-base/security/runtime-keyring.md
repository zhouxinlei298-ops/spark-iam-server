# 运行期 Keyring 契约与本地清理手册

日期：2026-10-07。实施基线：[已批准方案](../../implementation-plans/024-security-keyring-implementation-plan-20261007.md)。本说明不授权任何真实环境操作。

## 模块与依赖

模块名采用 `security-crypto`，涵盖 AES、HMAC 与密钥管理；内部 keyring 类名及 `spark.iam.security.keyring` 配置契约保持不变。

`security-crypto` 是同仓库、不可独立部署的技术库；`authorization-server` 和 `user-web-bff` 在各自进程显式导入 `SecurityKeyringConfiguration`。共享密码实现避免 BFF 两端维护两套新格式。它不依赖业务模块、数据库 Entity、Nacos 或 Redis；`shared-kernel` 只保留 tenant-context Header 名称。

模块的 `infrastructure` 按职责分为 `runtime`（运行期密钥注册、编解码与 purpose 服务）、`cleanup`（受控本机清理）和 `keygen`（材料生成工具）；`RuntimeSecurityKey` 仍保持包级可见。

业务模块依赖 `org.spark.iam.security.keyring.api` 的 purpose 服务。`RuntimeSecurityKey` 是 package-private，`SecretKey` 和材料副本仅在基础设施包内可用。Registry 只提供 `requireForWrite(purpose)` / `requireForRead(purpose, version)`；禁止业务模块注入 registry 或解析 envelope。AES 解密验证 envelope 的 keyId 与已登记 purpose/version 一致，不允许凭攻击者提供的标识选择其他用途。

## 新格式与配置

算法只允许 `AES_256_GCM`、`HMAC_SHA_256`。标准 Base64 解码必须正好 32 bytes，拒绝非标准编码、AES-128、AES-192。AES 使用 12-byte 随机 IV 和 128-bit tag。

- AES：`k1.<keyId>.<keyVersion>.<ivBase64Url>.<ciphertextAndTagBase64Url>`。
- HMAC：`k1.<keyId>.<keyVersion>.<base64UrlHmac>`，校验通过 `MessageDigest.isEqual` 比较 32-byte digest。
- AES AAD：`purpose 0x1F keyId 0x1F ASCII(keyVersion) 0x1F recordType 0x1F GLOBAL`，UTF-8。recordType 由 purpose 服务固定，social provider document 的 Data ID 进入对应 record type，保持文档之间及 subject/client-secret 之间的隔离。
- BFF canonical bytes：`source LF tenantId LF timestamp LF bearerToken`，UTF-8；拒绝字段中的 CR/LF。Header 名称不变。新旧 MAC 不兼容，signer/verifier 必须同批发布。
- 审计新格式对应 reference epoch 2；epoch 与材料版本不同，材料版本仍为正整数。没有旧 decoder 或旧 MAC verifier。

```yaml
apollo:
  security:
    keyring:
      fail-fast: true
      validate-on-startup: false
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          active-version: 2
          read-versions: [1, 2]
          versions:
            1: env:APOLLO_VERIFICATION_KEY_V1
            2: env:APOLLO_VERIFICATION_KEY_V2
        bff-tenant-context:
          purpose: BFF_TENANT_CONTEXT_SIGNING
          material-ref: env:APOLLO_BFF_CONTEXT_KEY
```

单版本默认 `active-version=1` / `read-versions=[1]`；`material-ref` 与 `versions` 互斥。所有 readVersions 必须有来源。第一阶段 scope 只允许 GLOBAL；同一 purpose/version 不能对应两个可读 keyId，因为 read API 不接受 keyId。READ_ONLY 可读不可写，DISABLED 禁止读写。

配置装配时验证标识、版本、重复 ACTIVE 与重复引用；使用时验证材料和重复已解析材料。`validate-on-startup=true` 时额外解析显式登记和 required 密钥。默认延迟读取不要求所有用途具备材料，但每次实际使用都失败关闭；第一阶段拒绝关闭 fail-fast。

材料引用仅支持 `env:`、`file:`、`property:`。文件必须是 owner-only、当前用户拥有的普通文件，路径各级不得是符号链接，长度最多 128 bytes；打开时 NOFOLLOW，并复核文件标识、权限、所有者、长度与修改时间。允许单个末尾换行。该能力要求 POSIX 文件系统。

所有用途必须在 `spark.iam.security.keyring.keys` 显式登记，不再自动读取旧配置路径。`property:` 仅解析登记项明确指定的属性，不能隐式注册用途。缺少用途时调用失败为 MISSING；已登记但来源不完整时配置校验失败。OSS 材料同样必须显式选择 env 或 file，不再自动 fallback；本次不迁移 OSS 消费方。TOTP pending 复用 verification purpose。

现有 social subject 列为 CHAR(64)、SMTP envelope 列为 VARCHAR(512)，本次不做 schema migration。业务适配器在写入前校验容量；过长 keyId/version 或 SMTP 输入失败关闭。social 默认 `social-subject` 与单/双位版本可表示，较长 metadata 必须在后续启用评审中单独解决，不能截断或改回旧格式。

材料生成使用独立 `SecurityKeyGenerator --purpose PURPOSE [--output /absolute/new/file]`，平台默认 SecureRandom；文件输出 CREATE_NEW、owner-only，拒绝覆盖。不要在终端录屏、构建日志或 Git 中保存生成结果。

## 独立清理命令

`KeyringCleanupCommand.main` 是唯一真实执行入口；没有 Spring bean、profile 自动注册、ApplicationRunner、HTTP API、前端菜单或定时任务。默认 `NONE`，甚至不打开 JDBC 连接。普通应用启动和 `mvn test` 不调用命令。

本次只完成离线实现和验证。包括 INSPECT 在内，真实 dev/test 连接必须由用户在当前对话显式提供环境、数据库标识、execution-id 和启动指令。

后续获得授权后，可在本机 IDE 中选择 `org.spark.iam.security.keyring.infrastructure.cleanup.KeyringCleanupCommand` main，使用包含 `security-crypto` 和匹配 JDBC driver 的本地 classpath；不启动 UserCenterApplication。命令支持 `jdbc:mysql://`、`jdbc:kingbase8://` 和 PostgreSQL 兼容分支；真实数据库方言、锁权限及 fsync 必须另行验收。JDBC driver 由本机运行 classpath 提供，技术库不自动注册 datasource。

只允许下列显式参数，密码通过 `APOLLO_KEYRING_CLEANUP_DB_USER` / `APOLLO_KEYRING_CLEANUP_DB_PASSWORD` 环境变量注入，禁止放入 URL、启动参数或仓库文件：

```text
--action=INSPECT|RESET_SENSITIVE|RESET_AUDIT
--execute=false|true
--runner-origin=LOCAL
--target-environment=DEV|TEST
--jdbc-url=jdbc:<registered-driver>://<registered-host>:<port>/<registered-database>
--expected-schema=<registered-schema>
--registered-targets=<DEV-or-TEST>|<registered-host>:<port>/<registered-database>
--execution-id=<new-unique-id>
--marker-directory=<absolute-owner-only-directory>
--confirmation-phrase=RESET_KEYRING_PROTECTED_DATA
--business-writes-frozen=true
--background-tasks-stopped=true
--audit-consumers-stopped=true
```

这些是参数语义，不是可直接执行的环境指令。`registered-targets` 支持逗号分隔的精确登记值。禁止多 host、URL 凭据、query 路由、未知 driver、生产环境标识及带 prod 的 host/database。登记本身必须经人工确认是 dev/test，代码无法证明一个伪装命名或本机隧道背后的环境性质；禁止登记生产及通往生产的隧道。

reset 即使 dry-run 也要求三项写入冻结确认；这些是操作人声明，runner 不调用健康、Nacos、Redis 或业务控制系统替代冻结。执行前必须独立停止业务写入、后台任务和 audit consumer，并检查数据库连接权限、同 schema、目标表存在、无导出外键、无触发器；MySQL 目标必须使用 InnoDB。MySQL 以 catalog 隔离；Kingbase/PostgreSQL 要求 search_path 的可见 schema 只有显式登记的 schema。未满足则 fail-closed，不自动修复 schema。

白名单 DML 固定为四条 DELETE：

- RESET_SENSITIVE：`sys_user_verification_credential`、`tenant_email_config`。
- RESET_AUDIT：`sys_iam_audit_record`、`sys_iam_audit_outbox`。

检查还会统计 social 三表、`sys_oss_storage_config` 和 `sys_login_log`。social 任一表或 OSS 表非零即阻断 INSPECT/reset；OSS 使用“任意配置非零即阻断”的保守判断，不读取 credential 内容。绝不删除 social、OSS、login log 或基础数据。版本统计只在数据库侧聚合 verification、SMTP 和 audit record 的固定字段；outbox 不提取 JSON 敏感正文，仅报告总数。

所有检查和 DELETE 均在独立事务内，持有 MySQL GET_LOCK 或 Kingbase/PostgreSQL advisory lock。逐表异常即停止并回滚；删除后重新 inspect，要求目标表为空且 login log count 不变。锁只协调 runner，不能代替业务冻结。

每次 execute reset 必须使用新的 execution-id，固定使用同一持久化 owner-only marker directory，并保留其文件。DELETE 前 CREATE_NEW、fsync `.pending`，成功提交后原子改名为 `.pending.done`。pending/done 均禁止重复 reset；pending 表示结果可能不确定，禁止删除标记后自动重试。只允许另开 INSPECT 进行人工复核。标记与 JDBC 无法原子提交，所以采用计划允许的 pending 策略。所有操作人/主机必须共享执行记录或使用同一个负责本机，禁止换目录、清空标记、换机器绕过记录。

报告只含结果类别、execution-id、环境标识、固定表名、count 和聚合版本；不输出 JDBC 异常、完整 SQL、材料、密文样例、明文或个人数据。真实环境必须另外保存删除前后的版本分布与 count 报告。

## 发布与退役

启用新写入前，按授权单完成真实环境冻结和清理，处理外部旧 Nacos 文档、Redis pending 状态、旧部署材料及备份。runner 不执行这些外部操作。本次代码可运行不代表发布门禁已经满足。

BFF signer/verifier 必须同批上线。旧 MAC 不再受信任；旧 AES/HMAC 存量不可读，verification 重新绑定、SMTP 重新录入。social 已有代码只做新格式接入和 mock 回归，不生成不存在的消费流程；真实 social 登录留待启用验收。OSS 现有 loader/resolver/seal 写路径未迁移，后续首次上线必须切换到本次 OssCredentialSealer 并验证新格式后再启用。

2026-10-07 按后续指令已移除旧 material source adapter 与 SMTP 旧配置绑定，统一使用显式 keyring 配置。保留元数据，不保留在线旧格式 decoder。RESET 分支在完成收敛后禁用或删除，归档执行记录。备份恢复仅可在隔离环境进行，不能把旧格式数据恢复进 new-only 环境。

## 离线验证记录

2026-10-07 使用 Zulu Java 8，Maven offline 模式完成：

- `mvn -o -pl authorization-server -am test`：全部 reactor 成功；authorization-server 1,499 个用例，0 failure/error、2 个既有条件跳过；BFF 139 个用例通过。明确设置 `APOLLO_UCENTER_PROTECTION_E2E=false`，未启动真实基础设施 E2E。
- 最终补充定向测试：keyring 31 个用例、消费方及装配 22 个用例全部通过；覆盖新 codec、purpose services、材料来源、重复登记、退役配置不再注册任何用途、独立 runner、MySQL/Kingbase/PostgreSQL mock 锁与 scope、pending/done 幂等、login log 保留、schema/engine 守卫及列容量。
- 更名为 `security-crypto` 后再次运行上述定向 reactor：31 个核心用例、22 个消费方及装配用例通过，BFF 编译通过。首次离线复验缺少 Maven 依赖，补齐本地缓存后验证成功；本次仅访问构建依赖仓库。
- `git diff --check`、新文档相对链接校验通过。新代码统一四空格格式，并补齐公共 API、配置字段和安全边界注释。

初始离线验证阶段未连接真实 dev/test 数据库，也未调用真实 Nacos、Redis、OSS 或第三方登录。后续本地完整服务演练按用户授权访问了本地 Nacos/Redis/数据库，未执行 runner 清理；证据见上线文档。未运行实际部署、真实 driver advisory lock、故障恢复、文件系统跨主机标记共享、设备或端到端业务验收。代码测试通过不等于真实环境清理或发布验收通过。

## 显式配置入口收敛验证

2026-10-07 删除旧 source adapter 后，Java 8 离线定向 reactor 通过，覆盖 registry/codec/runner、SMTP 配置与轮换、Spring 装配、BFF client/configuration。旧属性存在也不能注册缺失用途；property 仅能通过显式材料引用读取。未执行真实环境操作。

## 本地、开发、测试共用环境文件

本地、开发、测试共用 `local-security/test.env`；生产必须独立生成材料。该目录被 Git 忽略，位于资源打包目录之外，文件权限 0600、目录权限 0700。七个 purpose 使用彼此独立的 32-byte 标准 Base64 材料。不要打印、提交或上传到普通配置仓库。

已有材料不在启动时重新生成或轮换。需要首次生成时使用项目内 `SecurityKeyGenerator --purpose PURPOSE --output /absolute/new/file` 入口，由部署工具受控保存或注入；生成方式见[上线文档](../../deploy/security-crypto-rollout-20261007.md)。

Spring Boot 不会自动加载 `.env`。IDE 运行时通过环境文件加载支持读取 `local-security/test.env`；容器或服务管理器使用 env-file / EnvironmentFile 注入。`bootstrap-crypto.yml` 由 crypto profile 加载，仅包含七个显式 env 引用，适用于 local/dev/test；生产必须注入独立材料。启动时由 keyring resolver 验证材料，缺失或非法材料 fail-closed。一次性 Python/Shell 演练工具已移除。

开发与测试必须部署同一版本的 test.env，并验证应用材料装配；不能在各自机器重新生成不同材料。容器可使用 Docker/Compose env-file，服务管理器可使用 EnvironmentFile；具体目标路径、传输方式和服务重启尚未确认，当前未完成远端同步和启动验收。密钥变更不会自动重载 registry，必须按同批发布要求重启，BFF 与授权服务器使用一致配置。首次新格式启用前仍需完成旧数据处置。

本地真实材料装配验证（先由运行环境安全注入 test.env 的变量；显式执行，普通测试默认跳过此用例）：

```bash
APOLLO_LOCAL_KEYRING_SMOKE=true APOLLO_UCENTER_PROTECTION_E2E=false mvn -o -pl authorization-server -am test -Dtest=DevelopmentKeyringEnvironmentTest -Dsurefire.failIfNoSpecifiedTests=false
```

该测试只创建 SecurityKeyringConfiguration 的隔离 Spring 上下文，解析 bootstrap-crypto.yml，并验证七个用途的写入和版本 1 读取材料可加载。不会启动 UserCenterApplication、连接数据库或 Nacos/Redis/OSS；不代表完整业务启动验收。当前用户要求暂不连接开发、测试，远端同步留待后续明确启动。

完整本地启动与开发、测试、生产实施步骤见 [上线文档](../../deploy/security-crypto-rollout-20261007.md)。生产按无密钥历史数据的首次上线处理，不执行 runner 清理。

## 2026-10-08 开发阶段材料复用

按用户确认，test.env 的 verification、audit reference、social subject HMAC、social secret store 四个用途复用旧 apollo-user-iam-dev.yaml 中的标准 Base64/32-byte 材料。四份材料彼此不同；BFF 旧材料为 48 bytes，不符合新契约，BFF/SMTP/OSS 保留当前 32-byte 材料。旧 YAML 未修改，未恢复旧配置 fallback；沿用材料不提供旧数据格式兼容。生产继续独立生成材料，且不进行历史密钥清理。

替换后已复验：3 个显式本地材料演练用例全部通过；完整本地服务启动成功，Discovery/JWKS 200、health UP、未认证管理面 403。

2026-10-08 已删除无调用方的旧 SecretGenerator/SecretUtils 及对应测试。旧 YAML 输出入口和 AES-128/192 材料校验工具退役；生成统一使用 SecurityKeyGenerator，运行期校验统一由 keyring resolver 负责。
