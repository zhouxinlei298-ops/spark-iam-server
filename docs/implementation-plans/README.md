# 有效实施计划：按开发顺序导航

2026-11-08 更新：已删除旧计划、历史记录副本与修订前快照。主目录保留 **51 份有效/在办文档**（001–059 中除待进行项与已废弃项），**待进行计划统一移入 [pending/](pending/README.md)**，在 pending 内按 **0001 起**独立重新编号（原编号 020、023、052；0010 已执行并移入主目录 053；0014（现重排为 0004）为 2026-11-10 新增的登录防滥用方案；0011/0012 安全修复与 Path 计划已实施，2026-11-15 移回主目录 058/059；041–046 里程碑组〔原 pending 0003–0008〕经裁决于 2026-11-15 整体退役删除，残留需求点登记于 [pending/README 退役记录](pending/README.md)）。主目录新增从 **060** 追加（056 已用于 2026-11-15 改名专项，057 已用于 fastjson → Jackson 迁移，058 已用于安全修复总计划〔原 pending/0011〕，059 已用于 Path 改造〔原 pending/0012〕），pending 已于 2026-11-15 重排为连续编号 **0001–0004**（0009→0003、0014→0004），新增从 **0006** 追加（0005 为 2026-11-23 立项的 Maven 私服换址实施计划）（0013 闭环收敛已实施并移入主目录 055，0015 已开工移入主目录 057，0016 已被改名计划占用并移入主目录 056；0017 曾立项 work-apollo fastjson 清零专项、当日经用户裁决取消——fastjson 清零仅限 sparkzxl-framework 消费方；0003–0008 里程碑组已退役删除，历史编号不再对应 pending 内任何文档）。文档编号只表示开发与阅读顺序，不替代 Step、Phase、SQL、ADR 和验收项编号。

- 待进行（pending/）：未开工、草案或设计待评审的计划；开工后移回主目录并更新本索引。
- 主目录：已实施、在办、契约、runbook 与历史决策记录。

- [当前事实与证据摘要](../verification/current-document-baseline-20261019.md)：区分源码事实、历史验证与未核实状态。
- [环境验收与剩余项](../deploy/current-environment-acceptance-20261019.md)：旧记录删除后继续保留未完成门禁。
- [OSS 设计与数据语义](../architecture/oss-storage.md)、[OSS 验证汇总](../verification/oss-storage-acceptance.md)：已合并旧目录，实施以 021 为入口。

## 开发顺序

有效专项中的历史日期章节仅说明当时版本与环境。执行前以当前范围、源码和指定环境为准；不能将文件存在或编号靠前视为待重新执行。

### 001–013：基础、身份源与 Flow

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 001 | [SparkIAM 产品化扩展与治理实施计划](001-spark-iam-productization-roadmap.md) | 长期路线；具体当前任务以 036 和 041 为入口。 |
| 002 | [SparkIAM 产品化 ST1 门禁决策记录（2026-10-15）](002-spark-iam-productization-st1-gate-decision-20261015.md) | 有效替代决策：不恢复旧 ST1 绝对阻塞。 |
| 003 | [SparkIAM KT1 Apollo 受管签名密钥运维 Runbook](003-spark-iam-productization-kt1-signing-key-runbook-20260815.md) | 密钥操作参考，发布前核对环境与制品。 |
| 004 | [SparkIAM 产品化 ST2 安全审计基础设施实施记录](004-spark-iam-productization-st2-audit-foundation-20260815.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 005 | [SparkIAM 本地文件密钥配置](005-local-file-key-setup.md) | 本地密钥操作参考。 |
| 006 | [SparkIAM 生产 Issuer 与受管 JWK 配置](006-spark-iam-production-key-and-issuer.md) | 生产 issuer 与密钥约束。 |
| 007 | [SparkIAM 与 Apollo Parity 执行清单](007-spark-iam-apollo-parity-20260905.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 008 | [身份供应商平台落地执行计划](008-identity-provider-platform-execution-plan.md) | 身份源实施主计划，剩余阶段与环境条件继续核对。 |
| 009 | [应用能力管理与授权服务器扩展实施方案](009-application-capability-management-execution-plan.md) | 应用能力实施主计划，旧已完成阶段不重复执行。 |
| 010 | [社交登录重构最终方案与实施计划](010-social-login-redesign-plan.md) | 交互式社交登录，早期直连设计为历史。 |
| 011 | [默认 Flow 与租户自定义 Flow 独立管理实施计划](011-flow-default-and-tenant-custom-management.md) | Flow 独立管理；环境与剩余阶段继续跟踪。 |
| 012 | [Flow 结果边 `action` 列退役执行与回滚手册（阶段 1 / 阶段 2）](012-flow-edge-action-retirement-runbook.md) | 旧 action 退役步骤仅供历史；不能重放旧 SQL。 |
| 013 | [Flow WAITING 结果契约退役执行与回滚手册](013-flow-waiting-outcome-retirement-runbook.md) | 旧 WAITING 退役步骤仅供历史；不能重放旧 SQL。 |

### 014–019：凭证、认证与审计

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 014 | [Passkey 与附加验证接入实施计划](014-passkey-2fa-mfa-implementation-plan.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 015 | [WebAuthn ceremony 契约收敛发布](015-webauthn-ceremony-contract-cutover.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 016 | [部署可信域统一与 Passkey RP 配置落库实施计划](016-passkey-rp-config-and-trusted-domain-plan.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 017 | [Passkey 管理读模型迁移方案（已确认；本地 MySQL DDL 已执行，local/dev/test 数据已清理）](017-passkey-read-model-migration-plan-20261005.md) | 历史用户报告已执行，当前 schema 后验待核实。 |
| 018 | [密码/CA 扩展授权生产验收计划](018-password-ca-extension-grant-production-validation.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 019 | [开发测试环境部署与真机演练实施计划](019-dev-test-rehearsal-plan-20260923.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |

### 021–035：OSS、租户边界与宿主收敛

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 021 | [平台 OSS 配置与文件上传实施计划](021-oss-storage-file-upload-plan-20261006.md) | 当前范围仅本仓托管与附件链路；旧消费方冻结。 |
| 022 | [OSS clientType 扩展：实现基线与剩余验收](022-oss-client-type-extension-plan.md) | Sparkzxl 类型源码已有，发布与消费联动待核实。 |
| 024 | [运行期密钥 Keyring 收敛实施计划](024-security-keyring-implementation-plan-20261007.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 025 | [租户认证与管理端边界改造实施计划](025-tenant-auth-management-boundary-plan-20261007.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 026 | [OIDC 客户端退出与管理端退出落点实施计划](026-oidc-rp-initiated-logout-plan-20261009.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 027 | [RP-Initiated Logout 实施契约与环境验收](027-oidc-rp-initiated-logout-contract-20261009.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 028 | [多部署前端落点与部署级配置契约实施方案](028-multi-frontend-landing-and-deployment-contract-plan-20261010.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 029 | [spark-iam-server 数据保护适配模块完整实施计划](029-data-protection-adapter-implementation-plan-20261012.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 030 | [Administration SDK 标准收敛与旧消费方专有适配清理](030-administration-sdk-standard-convergence-20261014.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 031 | [企业宽功能面退役：当前口径与执行记录](031-enterprise-capability-retirement-plan-20261015.md) | 2026-10-26 定稿：仅保留 sys_enterprise 与 sys_enterprise_ca；三张表（auth/qualification/subject）SDK 契约面与 HTTP 管理面已退役，DB 脚本 v2/0007 人工执行。 |
| 032 | [IAM 准入与 PAR 宿主实施计划（2026-10-13）](032-iam-admission-par-host-plan-20261013.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 033 | [PAR 方案（三）：受信内部内省实施计划（2026-10-14）](033-par-trusted-introspection-plan-20261014.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 034 | [协议面能力与 Token 受众绑定设计计划（2026-10-15）](034-protocol-plane-token-binding-plan-20261015.md) | 有效专项；仅推进当前未闭环项，环境证据独立跟踪。 |
| 035 | [OSS 托管零静态配置：方案 A 与当前验收边界](035-oss-register-none-managed-only-handoff-20261015.md) | 方案 A 已定且 NONE 源码已有；不再讨论 B 主路径。 |

### 036–040：集成、协议与发布

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 036 | [SparkIAM 双仓库集成：当前基线与剩余工作](036-spark-iam-overall-implementation-plan-20261015.md) | 已有集成能力与剩余工作的主入口。 |
| 037 | [R-07：PAR 与交互恢复契约（Step 4 / SP2-0）](037-par-recovery-r07-contract-step4-20261016.md) | 恢复契约有效；实现已存在，环境另验。 |
| 038 | [Step 10：协议面与 audience 交付（2026-10-16，增量 1：SP4-1）](038-spark-iam-step10-protocol-plane-20261016.md) | 资源映射与上下文内省已有；保留环境负向矩阵。 |
| 039 | [SparkIAM 发布就绪清单：部署参数、影响评估与回滚（2026-10-16）](039-spark-iam-release-readiness-20261016.md) | 发布参数与影响清单，不是当前环境状态报告。 |
| 040 | [DDD 领域、契约与边界治理实施计划](040-domain-package-consolidation-plan-20261018.md) | 保留架构与验证依据；相关源码已进入 HEAD，部署未核实。 |

## 待进行（pending/，独立编号 0001 起；0010→053、0011→058、0012→059、0013→055 已迁出主目录）

未开工、草案或设计待评审的计划统一放在 [pending/](pending/README.md)；开工后移回主目录并更新本索引。

| 编号 | 原编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- | --- |
| 0001 | 020 | [审计留存周期实施计划](pending/0001-audit-retention-implementation-plan.md) | 设计完成、待实施；2026-11-15 按最新实现校准（§8 手动入口现状版、补 sys_client_auth_attempt）。 |
| 0002 | 023 | [审计归档与历史查询实施计划](pending/0002-audit-archive-history-query-plan-20261006.md) | 后置待启动；前置 021 OSS 闭环验收；2026-11-15 校准（v2 编号、0041 引用失效）。 |
| 0003 | 052 | [平台级密钥管理（内部消费）设计方案](pending/0003-platform-managed-key-plan-20261101.md)（重排前 0009） | 设计定稿待评审、未实施；用户裁决暂缓（改动过大）；2026-11-15 校准（包根、058 成对凭据实证）。 |
| 0004 | — | [登录防滥用、CAPTCHA 与高风险 Step-up 实施方案](pending/0004-login-abuse-captcha-risk-stepup-plan-20261110.md)（重排前 0014） | 评审稿；覆盖阈值立即锁定、可配置风险规则、IP/子网/全局防滥用、CAPTCHA、用户安全事件时间线与 Apollo/G 端能力分离；G 端 Step-up 优选 SMS OTP，内网默认观察不阻断；**实施任务书已定稿**（[0004-AGENT-TASK](pending/0004-AGENT-TASK.md)，整体式 P0–P6）；实施时机=release-20261115 发生产后空闲。 |

## 维护规则

总计划维护目标与依赖，专项维护任务与证据，发布台账维护实际环境门禁。新增计划按最大编号继续追加；若再次集中清理并获授权重排，需要同时修正文内编号、链接和索引。已删除文档不再保留导航占位文件。

## 047：公开账号入口安全

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 047 | [公开注册、验证码与密码重置安全实施计划](047-public-registration-security-plan-20261019.md) | 2026-10-20 基础密码注册边界已本地实现，完整公网安全包仍待评审与目标环境验收；配套 [ADR、详细设计与图册](../architecture/public-registration-security/README.md)；2026-10-23 选定 ALTCHA 自托管为挑战供应商（[适配器设计](../architecture/public-registration-security/altcha-challenge-adapter-design.md)）。 |

## 048：OAuth 宿主异常与响应契约

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 048 | [OAuth/OIDC 宿主异常与响应契约统一实施方案](048-oauth-host-failure-contract-plan-20261022.md) | 本地实施完成；定义一次翻译、一次渲染、一次写出，宿主 SPI 失败契约、局部 catch 白名单、架构门禁与自动化中间件故障注入；真实 Redis/数据库停机演练待目标环境窗口；配套 [流程图](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg)。 |

## 051：敏感操作 MFA 二次验证

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 051 | [敏感操作 MFA 二次验证闭环方案](051-sensitive-operation-stepup-plan-20261031.md) | M1+M2+M3 已实施并验收；enforce-only 已固化（缺证据一律 403）；2026-11-01 修复后真机演练通过（§17）；**2026-11-04 已随 spark-user-web 同批发布至开发环境，§4 发布后验收待回填**；跨仓影响 spark-user-web；配套 [闭环时序图](../diagrams/process/authn-mfa/sensitive-stepup-sequence/051-sensitive-operation-stepup-plan-20261031.svg) 与 [交互状态机](../diagrams/process/authn-mfa/sensitive-stepup-interaction/051-sensitive-operation-stepup-interaction-20261031.svg)。 |

## 053：AI 对抗式代码审计

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 053 | [AI 对抗式代码审计计划（已执行）](053-ai-adversarial-code-audit-20261104.md) | run-2 已执行；1 confirmed + 7 needs-validation + 3 rejected；产物见 [docs/security/ai-audit-20261104](../security/ai-audit-20261104/README.md)；修复与 Path 计划已实施并迁出为 058/059。 |

## 054：标准 OIDC 退出收敛

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 054 | [标准 OIDC RP-Initiated Logout 收敛方案](054-standard-oidc-logout-plan-20261110.md) | **已实施（本地提交，未推送、未生产验收）**：确认策略收敛为 `CONFIRMATION_REQUIRED` / `CONFIRMATION_NOT_REQUIRED`；免确认由 `id_token_hint` 的 `sub`+`sid` 绑定当前 SSO 会话；删除 `logout_intent` 参数、HMAC 票据与 `/internal/logout-intents`；BFF 改为标准 RP 并在服务端会话保存 ID Token；迁移脚本 0012（MySQL/PostgreSQL）。 |
| 055 | [敏感操作 MFA 闭环收敛与 Redis Cluster 跨槽修复方案](055-sensitive-operation-closure-plan-20261113.md) | **已实施（本地提交，未推送、真机验收待用户执行）**：非密码会话/会话过旧死路改挑战内密码再验证知识步（按验证方法判定）；总开关全链路关闭（DISABLED 热切换）；审计 reason 细分 + bypass 标记；Cluster P1 BFF 会话脚本拆单键（ef25289）+ P2 挑战族 hash tag/两段式 CAS（e7fca5c，重新启用 enabled 硬前置已具备）；修订 051 B2 死路与开关半残裁决（051 §18）。 |
| — | [可信 SSO 退出与多实例确认方案（已废弃）](trusted-sso-logout-intent-plan-20261106.md) | 历史设计，被 054 取代；`logout_intent`/票据机制已从代码删除，仅保留共享确认存储、会话代际绑定与 BFF 退出事务等被 054 继承的内容。 |

## 056：spark 层面 org.apollo → spark 改名

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 056 | [spark 层面 org.apollo → spark 系改名方案](056-spark-layer-rename-plan-20261114.md) | **已实施（2026-11-15，本地全绿；Nexus 发布 / Redis 清缓存 / dev 真机演练待发版窗）**：spark-data-protection 先行（d59b502）→ spark-iam-server 主改名（9a45d37，全量测试绿含 2328）→ 消费方锁步（platform 04241b4 / iam-server c758980）；目标根 com.github.sparkzxl；data-gateway-sdk 豁免；iam-business 5 处存量 test-compile 错误与改名无关（stash 实证）。 |

## 057：fastjson → Jackson 迁移

| 编号 | 文档 | 当前用途 / 限制 |
| --- | --- | --- |
| 057 | [fastjson → Jackson 迁移方案](057-fastjson-to-jackson-migration-plan-20261114.md) | **已实施（2026-11-15 本地全绿，Nexus 发布与 dev 真机演练待发版窗）**：清零范围=spark-iam-server（bab1558）/ spark-iam（a6c8d860）/ spark-data-protection（bfe8d80）三仓第一方代码；**框架层（sparkzxl-framework）经用户裁决终态保留 fastjson 不宜动（下游引用面+信创），2923efc0 已 revert（255a97da/204ae1ef）**；下游 apollo-workflow 5439a1c 保留（锁步依赖消解）；server 全量 2329 绿、守卫主体收窄至本仓包根；flow content_hash 重算 dev 演练与发版配套见 057 §11.3–§11.5。 |
| 058 | [spark-iam-server 审计修复清单与实现方案（原 pending 0011）](058-security-remediation-plan-20261105.md) | **已实施（U0–U9 全部落地，feat-security-remediation 已合并 master；2026-11-10 §9 验收清单全勾，多数项经用户确认随生产发布验证）**：A-01 console 授权判定链（resource/scope/userType）、A-02 四裸前缀 Bearer 收编、A-03 租户上下文信任、A-04/A-05 数据源 SSRF 与 preQuery 后置、A-06/A-07 写门禁与反向门禁、A-08 内部 token fail-closed、A-09 BFF 签头准入、A-11 全局表写守卫、A-12 Dubbo 消费方 allowlist、A-13 TOTP 重放防护、A-14 审计脱敏、A-17 iconfont 自托管、A-22 `//`/XFF 伪造拒绝、R-01/R-02/R-03；A-10/A-16 裁决不适用；配套 A-01 绑定 SQL 0009 双方言 + RUNBOOK；实施跟踪见 [IMPLEMENTATION-TRACKER](../security/ai-audit-20261104/IMPLEMENTATION-TRACKER-20261105.md)。 |
| 059 | [Path 改造实施计划（原 pending 0012）](059-path-migration-plan-20261105.md) | **已实施（2026-11-05，随 U1/U3/U4/U5 落地）**：SDK 硬切 `/internal/api/v1/**`、`/me` 双前缀→U5 删别名、BFF allowlist 收窄、旧路径 404；Phase 4 文档同批完成；真机回归与旧路径流量观测待运维（tracker U5 偏差）。 |
| 060 | [数据源 SSRF 信任集反向移植登记（2026-12-03）](060-datasource-ssrf-trustset-reverse-port-20261203.md) | **已实施（2026-12-03，feature-otel）**：A-04 白名单升级为「信任集跟随主数据源」（与 uc 同构，差异仅包根/前缀/键形；主源键形经 Nacos 物料实证 `spring.datasource.url`）；同日二次裁决 `spark-iam.datasource.allowed-cidrs` **作废删除**（`DatasourceSecurityProperties` 移除，信任来源仅主数据源地址）；11 例策略单测全绿、全模块 2366 例 0 失败；真机启动验证归用户。 |
