> 首次初始化与 Kubernetes、Docker Swarm、无容器接入统一使用 [密钥交付运行手册](security-materials-runbook.md) 和 scripts/security/security-materials.py；开发/测试复用已有材料。

> 2026-10-09 配置来源更新：local/dev/test 的 keyring 登记、文件来源及 unwrapping-key-file 统一在各环境 Nacos 中管理，bootstrap-local/dev/test.yml 不再重复声明。APOLLO_SECURITY_KEY_DIR 仍由启动环境注入，实际密钥文件保留在外部 security/ 目录。

> 2026-10-09 当前本地、开发、测试配置：统一从外部 `security/` 目录读取现有材料，不打包密钥。启动环境设置 `APOLLO_SECURITY_KEY_DIR` 为绝对目录；七个 keyring 来源使用 `file:${APOLLO_SECURITY_KEY_DIR}/keyring/<文件名>.key`，解包来源使用 `file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1-dev.bin`。开发、测试分发同一套受控材料，不重新生成。旧 `secret/` 已移除，历史 test 解包文件保留在 `security/protection/`，切换共用 dev 解包文件前须确认已有密文使用的 KEK。
>
> Nacos 中若仍覆盖 env/classpath 或旧 secret 路径，需同步更新为外部文件路径。本地修改不代表远端配置已生效。构建使用正常命令并执行 clean，JAR 中不得包含 security/ 或 secret/ 密钥资源。下文 test.env 注入方式为历史说明，不作为当前文件部署步骤。

# Security Crypto 本地演练与开发、测试、生产上线步骤

日期：2026-10-07。适用范围：运行期七个 keyring purpose；不包含 OAuth/OIDC signing key、data-protection signing/unwrapping key 的生成或替换。生产按用户确认没有密钥相关历史数据，不安排历史清理。

## 当前配置与材料契约

所有用途从 `spark.iam.security.keyring.keys` 显式登记。旧 material source adapter 与 SMTP 旧材料绑定已删除，缺少登记不会自动读取历史属性。`bootstrap-crypto.yml` 通过 crypto profile 加载，包含下表 env 引用；文件中没有密钥值。

| purpose | 环境变量 |
| --- | --- |
| VERIFICATION_SECRET_ENCRYPTION | APOLLO_VERIFICATION_KEY |
| BFF_TENANT_CONTEXT_SIGNING | APOLLO_BFF_CONTEXT_KEY |
| AUDIT_REFERENCE_HMAC | APOLLO_AUDIT_REF_KEY |
| SOCIAL_SUBJECT_HMAC | APOLLO_SOCIAL_SUBJECT_KEY |
| SOCIAL_SECRET_STORE_ENCRYPTION | APOLLO_SOCIAL_SECRET_KEY |
| TENANT_EMAIL_PASSWORD_ENCRYPTION | APOLLO_SMTP_PASSWORD_KEY |
| OSS_CREDENTIAL_SEALING | APOLLO_OSS_SEALING_KEY |

下列独立路径变量是旧部署模板的名称；文件部署现统一使用文末的 `APOLLO_SECURITY_KEY_DIR`：

| 用途 | 环境变量 | 内容类型 |
| --- | --- | --- |
| Data Protection 解包密钥 | APOLLO_UNWRAPPING_KEY_FILE | 文件或资源位置 |
| Authorization Server 托管签名密钥根目录 | APOLLO_SIGNING_KEY_DIR | 目录路径 |
| Authorization Server 签名 JWK Set | APOLLO_SIGNING_JWK_FILE | 文件或资源位置 |

`_KEY` 表示 keyring 的 32-byte 标准 Base64 材料，`_FILE` 表示文件/资源位置，`_DIR` 表示目录。变量名不带环境标识；环境及版本由部署配置和 keyring 元数据管理。上述三个路径变量仍由各自组件消费，不属于七个 keyring purpose；test.env 由 IDE、容器或服务管理器加载；文件部署统一注入 APOLLO_SECURITY_KEY_DIR，旧路径变量仅用于尚未更新的部署模板。2026-10-08 改名只调整引用和 env 键名，现有材料值不变，不保留旧变量名别名。部署时需同步改名。

每个 purpose 独立使用标准 Base64 编码的 32-byte 材料，禁止跨用途复用。本地、开发、测试共用 `security/test.env`；生产材料独立生成，不能复制 test.env。当前新写入版本为 1、read-versions 为 [1]。registry 启动后固定元数据，不支持依赖 Nacos 动态刷新来轮换材料。

`test.env` 不入 Git、不放入资源目录、不进入 JAR。文件权限 0600、父目录权限 0700；容器用户或服务用户需拥有相应文件。启动日志、配置导出和发布记录只保存用途、keyId、版本、权限及结果，不记录材料。

## 本地运行与验证

### 本机文件读取调整（2026-10-09）

本机 local Profile 在 `bootstrap-local.yml` 中覆盖七个 material-ref，读取 `${APOLLO_SECURITY_KEY_DIR}/keyring/*.key`。启动环境设置 `APOLLO_SECURITY_KEY_DIR` 为本仓库 `security` 的绝对路径。解包密钥读取 `file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1-dev.bin`，由现有开发解包材料原样复制。文件由现有 test.env 对应材料原样转换，没有重新生成密钥；目录权限 0700、文件权限 0600，均不入 Git，也不进入 JAR。本机启动不再需要注入七个 APOLLO_*_KEY 变量；其他启动环境变量及独立 signing/unwrapping 路径继续按各自配置提供。开发、测试仍使用原 env 来源，生产独立生成材料。

本机隔离装配验证可不加载 test.env，执行：

```bash
APOLLO_SECURITY_KEY_DIR="$PWD/security" APOLLO_LOCAL_KEYRING_FILE_SMOKE=true APOLLO_UCENTER_PROTECTION_E2E=false mvn -o -pl authorization-server -am test -Dtest=DevelopmentKeyringEnvironmentTest -Dsurefire.failIfNoSpecifiedTests=false
```

迁移到其他本机目录时只需调整 APOLLO_SECURITY_KEY_DIR；远端 Nacos 若登记同名 keyring 来源，还须核对最终生效配置。此调整未发布远端配置。


1. 选择 Java 8，确认本地 Nacos、Redis、MySQL 可用。local 服务读取 bootstrap-local.yml；未授权时不执行数据库清理或迁移。
2. 本机启用 `local` Profile，七个 keyring 用途按上节读取文件；以下环境变量加载方式适用于仍使用 env 来源的部署。命令行或容器运行时通过已有环境注入工具加载相同文件。已有材料不重新生成、不在启动时轮换。首次生成使用本文的 OpenSSL 命令。
3. 在环境变量已注入的终端显式执行隔离装配测试：

```bash
APOLLO_LOCAL_KEYRING_SMOKE=true APOLLO_UCENTER_PROTECTION_E2E=false mvn -o -pl authorization-server -am test -Dtest=DevelopmentKeyringEnvironmentTest -Dsurefire.failIfNoSpecifiedTests=false
```

该用例不会启动 UserCenterApplication，也不代表真实业务验收。

> 可执行 jar 名称说明：`authorization-server` 的 `finalName` 已从 `apollo-user-center` 变更为
`spark-iam-server`（ADR-0007 模块统一）。其他带日期的发布/验收文档中出现的 `apollo-user-center.jar`
属于当日构建的历史记录，不随更名改写。

4. 从 IDE 启动主应用，或在环境变量已注入的终端构建并运行：

```bash
APOLLO_UCENTER_PROTECTION_E2E=false mvn -o -pl authorization-server -am package -DskipTests
java -jar authorization-server/target/spark-iam-server.jar --spring.profiles.active=local --spark.iam.security.keyring.validate-on-startup=true
```

5. 启动前端代理并核对 `.env.development` 指向本地后端：

```bash
cd ../spark-user-web
pnpm dev --host 127.0.0.1 --port 3000 --strictPort
```

核对 Discovery、公开 JWKS、健康端点及未认证管理面响应；使用实际部署公布的 issuer 和 JWKS 地址，不将固定本机地址检查当作通用验收。完整登录、真实设备、SMTP、social 登录和 OSS 调用需独立业务验收。

一次性 Python/Shell 启动与协议演练工具及其专属日志配置已清理。下方历史验收记录仅描述当时结果，不代表当前环境已经再次验收。

## 开发与测试上线

1. 确认目标环境、数据库、配置命名空间、应用/BFF 部署单元及允许的执行窗口。当前没有执行远端同步或发布。
2. 分发本地已校验的同一份 test.env 到开发、测试的受控目录，保留权限。不要在每台机器重新生成材料；各主机验证应用装配，确保部署来自同一受控版本。传输使用既有安全发布渠道，不将文件提交仓库或附在工单中。
3. 更新应用/BFF 配置为显式 keyring 登记和 env/file 来源，删除旧属性路径的部署依赖。env 文件需由启动器实际加载：IDE 环境文件加载、Docker/Compose env-file 或 systemd EnvironmentFile；Spring Boot 自身不会自动读取 .env。
4. 盘点旧 verification/SMTP/audit 数据、Redis pending 和外部 social 文档。新实现无旧格式 decoder；新格式启用前必须处置实际存在的旧数据。没有相关旧数据时无需 reset。
5. 如需要受控清理，停止业务写入、后台任务和 audit consumer，保存受控备份及聚合 count/version 报告。由操作者在明确授权单下从本机运行独立 KeyringCleanupCommand，先 INSPECT，再按范围 dry-run/execute；环境仅允许 DEV/TEST，execution-id 每次唯一。精确参数与保护条件见 [运行手册](../knowledge-base/security/runtime-keyring.md#独立清理命令)。不在服务启动时执行清理。
6. runner 只允许 verification/SMTP 或 audit 两组白名单 DELETE；social/OSS 数据非零、schema/外键/触发器/锁条件不满足时会阻断。不能绕过守卫，也不能临时扩大 SQL；先解决对应数据处置方案。Redis pending 与外部文档不由 runner 清理。
7. signer/verifier 同批部署并使用一致 BFF purpose 材料、keyId、版本。启动时设置 spark.iam.security.keyring.validate-on-startup=true，确认材料加载成功后开放流量。
8. 验证凭据绑定/TOTP pending、SMTP 配置保存读取、审计引用、BFF tenant context 与各启用的 social 流程，确认新格式、拒绝旧格式及错误不泄露材料。检查容量：social subject HMAC 列 CHAR(64)，SMTP envelope 列 VARCHAR(512)，超限必须失败，不能截断。
9. 归档发布版本、元数据、执行报告与验收结果。失败时停止开放流量，使用同一材料恢复已验证的新格式版本；不能在新格式数据产生后直接回滚到仅认识旧格式的代码。

## 生产首次上线：无历史清理

1. 确认生产独立命名空间、网络目标、服务账号与 secret 分发方式，保持与 test.env 隔离。生产不运行 INSPECT、RESET_SENSITIVE 或 RESET_AUDIT，不删除任何密钥相关历史表数据。
2. 为七个 purpose 独立生成生产材料。可以使用受控生成器或符合契约的 KMS 数据密钥生成流程；本次没有实现 KMS provider。采用文件分发时，可在受控生成环境使用以下命令，每个用途执行一次，输出路径必须不存在，父目录预先创建且仅 owner 可访问：

```bash
# 首次生成一个用途的材料；输出路径必须不存在。
umask 077
set -o noclobber
openssl rand -base64 32 > /受控绝对目录/keyring/用途-v1.key
```

生成材料只重定向到受控文件，不打印到终端；本次不执行生产生成命令。

3. 将生成文件通过生产 secret 渠道交付，配置 file:/run/secrets/<purpose-version>；或者将值注入上述同名环境变量。Docker Secret 的实际 uid/gid/mode 必须与应用用户及 resolver owner-only 检查一致，不能依赖默认 0444；Compose 文件 Secret 的权限行为须单独核对。禁止符号链接。生产环境变量名称可与开发相同，但值必须独立。
4. 配置七个显式用途、稳定 keyId、active-version=1、read-versions=[1]，启用启动校验。核对 social/SMTP 列容量，不因生产首次上线而假定任意 keyId 都能入库。OSS 现有消费路径尚未迁移，若要启用 OSS，需要先完成独立接入验收。
5. 同批部署 BFF signer/verifier，完成正常启动、Discovery/JWKS、未认证保护、BFF 授权及启用的 purpose 业务验收。生产的 JWT signing key 和 data-protection key 按各自既有流程提供，文件路径统一从 APOLLO_SECURITY_KEY_DIR 定位，不由 test.env 或本次生成器替换。
6. 验收通过后开放流量，记录部署版本和非敏感 key 元数据。生产首次上线没有旧数据处置步骤；只有首次初始化和新数据写入验证。

## 后续轮换与恢复

保留正在使用的稳定材料，重启不得生成新值。轮换时生成新版本，先准备新旧 read-versions 与来源，再同批切换 active-version；确认历史新格式数据均可读后才退役旧版本。BFF 两端必须同步理解新版本。密钥备份由 secret 管理渠道负责，恢复必须与 keyId/version 对应；不要覆盖同版本材料。当前没有实时热轮换或 KMS 远程操作实现。

## 验收记录

2026-10-07 本地演练完成，证据如下：

- Java 8 完整 reactor test：security-crypto 31 用例、BFF 139 用例、authorization-server 1,504 用例；failure/error 均为 0，authorization-server 2 个既有条件跳过。设置 APOLLO_UCENTER_PROTECTION_E2E=false；3 个显式本地材料演练用例实际执行、未跳过。
- package 成功；完整 UserCenterApplication 使用 test.env 启动，启动材料校验开启。解决本地日志和 Dubbo metadata 缓存权限路径问题后，没有对应权限错误或缓存保存重试。
- 本地检查脚本返回 PASSED：Discovery 200、公布的 JWKS URL 200（1 个公钥，无私钥字段）、health UP、未认证管理面 403。前端代理位于本地 3000，后端位于 8701。
- test.env 生成、稳定复用、0600/0700 权限、七用途映射、子进程加载及无效/缺失/符号链接拒绝检查通过；材料未写入日志、文档、Git 或 JAR。
- 未运行真实数据库清理或迁移；只读核对本地 Nacos 配置并启动本地应用。本地启动会按应用正常逻辑访问本地数据库/Redis/Nacos，本次没有声称数据库全程零写入。

远端开发、测试和生产均未执行；生产独立材料未生成。完整登录与真实设备、SMTP 投递、第三方 social 登录、OSS 消费路径、KMS/Docker Secret 真正部署均未验收。上述成功范围为本地密钥链路、完整服务启动、公开协议与未认证边界。

## 2026-10-08 开发阶段材料复用

按用户确认，test.env 的 verification、audit reference、social subject HMAC、social secret store 四个用途复用旧 apollo-user-iam-dev.yaml 中的标准 Base64/32-byte 材料。四份材料彼此不同；BFF 旧材料为 48 bytes，不符合新契约，BFF/SMTP/OSS 保留当前 32-byte 材料。旧 YAML 未修改，未恢复旧配置 fallback；沿用材料不提供旧数据格式兼容。生产继续独立生成材料，且不进行历史密钥清理。

替换后已复验：3 个显式本地材料演练用例全部通过；完整本地服务启动成功，Discovery/JWKS 200、health UP、未认证管理面 403。

## 2026-10-08 短名称契约验证

七个材料变量与三个文件/目录变量已按上述短名称同步，原材料值保持不变。新名称的 registry 10 用例及本地真实材料演练 3 用例通过；新 JAR package 成功，完整本地服务启动校验通过，Discovery/JWKS 200、health UP、未认证管理面 403。旧变量名不保留别名；远端部署配置未同步。

## 生产密钥生成命令：普通文件部署

生产材料在首次部署前由操作者显式生成，或由受控发布任务生成；应用正常启动不执行生成。无需 Docker Secret，可以直接使用应用运行用户拥有的普通文件。生成机器、交付渠道和备份由发布负责人确认；以下命令是实施说明，本次没有执行生产材料生成。

先在构建机使用 Java 8 构建生成器；也容器部署无需 Maven 或应用 JAR。首次初始化在受控机器执行 Bash：

```bash
set -euo pipefail
umask 077
APOLLO_SECURITY_KEY_DIR=/opt/apollo/secrets
install -d -m 700 "$APOLLO_SECURITY_KEY_DIR/keyring" "$APOLLO_SECURITY_KEY_DIR/protection"
set -o noclobber
for name in verification bff-context audit-ref social-subject social-secret smtp-password oss-sealing; do
  openssl rand -base64 32 > "$APOLLO_SECURITY_KEY_DIR/keyring/$name-v1.key"
  chmod 600 "$APOLLO_SECURITY_KEY_DIR/keyring/$name-v1.key"
done
# 仅首次初始化新数据保护环境；已有 wrappedDek 必须沿用对应 KEK。
openssl rand 16 > "$APOLLO_SECURITY_KEY_DIR/protection/unwrapping-key-v1.bin"
chmod 400 "$APOLLO_SECURITY_KEY_DIR/protection/unwrapping-key-v1.bin"
test "$(wc -c < "$APOLLO_SECURITY_KEY_DIR/protection/unwrapping-key-v1.bin" | tr -d ' ')" -eq 16
```

七个 keyring 文件是 32 字节的 Base64 文本；解包 .bin 是 16 字节原始 SM4 KEK，不加换行、不做 Hex/Base64 编码。两种材料不能互换。开发/测试分发现有材料，不运行生成命令。Secret 创建、挂载及 KEK 轮换限制见 [数据保护部署手册](../../../apollo-data-protection/docs/deployment-guide.md)。

以上命令生成七个 keyring purpose 和一个新的解包 KEK。APOLLO_UNWRAPPING_KEY_FILE 对应的解包材料、APOLLO_SIGNING_JWK_FILE 对应的 JWK Set 和 APOLLO_SIGNING_KEY_DIR 下的托管签名材料属于各自既有流程，不能用这些 Base64 文件替代。

## apollo-user-iam-dev.yaml 如何配置

本地文件 `authorization-server/src/main/resources/temp/apollo-user-iam-dev.yaml` 是环境配置资料，不是 Spring 自动加载的资源。部署侧通常将其内容按既有流程合并到目标 Nacos namespace/group 的 `apollo-user-iam.yaml`；具体配置目标以发布单为准。不要仅修改 temp 文件就认为远端配置已生效。本次只提供配置说明，未发布 Nacos 配置。

合并下列配置时，保留原 YAML 的其他设置，并在已有的 apollo/protection 节点下合并子节点；不要添加重复顶层节点。运行时 source 只选择一种：开发/测试使用 env，生产普通文件部署使用下一节 file。bootstrap-crypto.yml 已提供 env 登记，若在 Nacos 配置中重复登记，应确保 keyId/purpose/version 一致，并核对最终生效来源；生产 file 配置需要覆盖全部七个 material-ref，不能混用开发默认材料。

### 开发、测试：读取 test.env 的七个变量

将下面片段合并到 apollo-user-iam-dev.yaml；测试配置采用相同变量名和用途登记，材料由共用 test.env 提供。不要再添加已删除的旧 verification.encryption-key、reference-hmac-secret、subject-hmac.secret 等字段。

```yaml
apollo:
  security:
    keyring:
      fail-fast: true
      validate-on-startup: true
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_VERIFICATION_KEY
        bff-tenant-context:
          purpose: BFF_TENANT_CONTEXT_SIGNING
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_BFF_CONTEXT_KEY
        audit-reference:
          purpose: AUDIT_REFERENCE_HMAC
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_AUDIT_REF_KEY
        social-subject:
          purpose: SOCIAL_SUBJECT_HMAC
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_SOCIAL_SUBJECT_KEY
        social-secret-store:
          purpose: SOCIAL_SECRET_STORE_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_SOCIAL_SECRET_KEY
        tenant-email:
          purpose: TENANT_EMAIL_PASSWORD_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_SMTP_PASSWORD_KEY
        oss-sealing:
          purpose: OSS_CREDENTIAL_SEALING
          active-version: 1
          read-versions: [1]
          material-ref: env:APOLLO_OSS_SEALING_KEY
```

Spring Boot 不会自动读取 test.env。开发/测试部署通过容器 env-file 或服务管理器 EnvironmentFile 注入七个变量；IDE 本地运行通过环境文件加载支持读取 `security/test.env`。启动 Profile 分别选择 dev/test/local。应用无法访问某个材料时，validate-on-startup=true 会拒绝启动，不会回退到旧配置。

### 生产：读取独立生成的普通文件

在生产独立 namespace/group 的 apollo-user-iam.yaml 中合并下列配置。它对应上面的七个输出文件，普通服务器部署即可使用，无需 Docker。该片段不得写入开发环境并指向生产文件。

```yaml
apollo:
  security:
    keyring:
      fail-fast: true
      validate-on-startup: true
      keys:
        verification-secret:
          purpose: VERIFICATION_SECRET_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/verification-v1.key
        bff-tenant-context:
          purpose: BFF_TENANT_CONTEXT_SIGNING
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/bff-context-v1.key
        audit-reference:
          purpose: AUDIT_REFERENCE_HMAC
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/audit-ref-v1.key
        social-subject:
          purpose: SOCIAL_SUBJECT_HMAC
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/social-subject-v1.key
        social-secret-store:
          purpose: SOCIAL_SECRET_STORE_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/social-secret-v1.key
        tenant-email:
          purpose: TENANT_EMAIL_PASSWORD_ENCRYPTION
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/smtp-password-v1.key
        oss-sealing:
          purpose: OSS_CREDENTIAL_SEALING
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/oss-sealing-v1.key
```

将 file 路径按部署目录统一调整后，用正常生产启动方式加载相应配置即可，不需要 test.env，也不需要在 shell 中读取七个文件的内容。完成启动材料校验与发布验收后开放流量；生产没有历史清理步骤。

### 统一密钥根目录变量

文件部署统一使用 `APOLLO_SECURITY_KEY_DIR`，值是应用可访问的绝对目录路径，不带 `file:` 前缀。它只指定文件位置，不包含密钥值。七个 keyring 材料、解包密钥与签名材料保持各自格式、用途和生命周期。

| 材料 | 根目录内路径 |
| --- | --- |
| 七个 keyring 材料 | `keyring/<purpose>-v1.key`，具体文件名见上方配置 |
| Data Protection 解包密钥 | `protection/unwrapping-key-v1-dev.bin`（本地；其他环境按实际版本和文件名配置） |
| 签名 JWK Set | `signing/jwk-set.json`（按现有签名模式提供） |
| 托管签名材料目录 | `signing/managed`（仅托管模式使用） |

本机启动环境设置：

```bash
export APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/apollo-user-center/security
```

生产可设置为 `/opt/apollo/secrets`。IDE 在运行配置中注入同一个变量，Spring Boot 不会自动加载 `.env`。以下配置合并到目标环境已有节点，解包文件名按该环境实际材料调整：

```yaml
apollo:
  authorization-server:
    signing-key:
      jwk-set-file: file:${APOLLO_SECURITY_KEY_DIR}/signing/jwk-set.json
      managed:
        private-key-root: ${APOLLO_SECURITY_KEY_DIR}/signing/managed
protection:
  nacos-key-provider:
    unwrapping-key-file: file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1-dev.bin
```

签名配置示例只用于路径统一，不因套用示例启用新的签名模式。当前本机只转换七个 keyring 路径并复制既有开发解包材料，没有生成或搬迁签名材料。环境部署改用该模板后，不再需要分别注入 APOLLO_UNWRAPPING_KEY_FILE、APOLLO_SIGNING_KEY_DIR、APOLLO_SIGNING_JWK_FILE。远端仍使用旧模板时需同步更新配置，单独注入根目录变量不会改变远端原有属性表达式。本次未发布远端配置。

完整配置验收包括：目标环境与 profile 正确、最终配置来源正确、用途只指向本环境材料、BFF 两端一致、文件权限与版本满足契约。不要通过打印配置全集验收密钥。
