# 业务实施方案

实施方案只记录仍需执行的上线、迁移、灰度、回滚或评审工作。已完成的 DDD 模块化、Administration 多协议集成、BFF 模块化收口和统一授权交互设计，均以稳定约束和流程图沉淀到[知识库](../knowledge-base/README.md)；其原始实施材料仅保留为历史证据，不作为活跃计划跟踪。

> **找"怎么发布"请去 [../deploy/](../deploy/README.md)**：发布单、维护窗口执行清单、发布门禁与回滚 Runbook 已集中到 `docs/deploy/`。本目录只保留方案、设计与一次性交付记录。

> **目录归位说明（2026-10-14）**：以下文档原先放在 `docs/migration/`，但它们不是数据/schema 迁移文档，而是设计、配置、切换与退役方案，已迁到本目录。
> 与 SQL、数据迁移和 schema 契约相关的材料只保留在 `scripts/sql/`（本服务唯一 MySQL 脚本集）与 `docs/migration/oss-storage-20261006/`（OSS 结构契约与验收留证）。

| 方案 | 入口 | 当前用途 |
| --- | --- | --- |
| 生产 Issuer 与受管 JWK 配置 | [配置说明](spark-iam-production-key-and-issuer.md) | 生产发行方地址与受管密钥文件的部署约束；不是数据迁移步骤 |
| 本地文件密钥配置 | [配置说明](local-file-key-setup.md) | 本地/联调环境的文件密钥准备 |
| SparkIAM-only 协议栈切换 | [切换方案](atomic-protocol-cutover.md) | 协议栈只保留 SparkIAM 实现的一次性切换方案，含 `master` 客户端与回调登记口径 |
| 本地联调与数据刷新排障参考 | [排障参考](spark-iam-local-debugging-reference.md) | 本地前端/后端联调基线、`invalid_client` 等故障处置与刷新后自查 SQL |
| 社交登录重构最终方案 | [实施计划](social-login-redesign-plan.md) · [数据模型图](../diagrams/social-login-data-model.drawio) | 标准社交登录重构：身份绑定模型、一次性 state、绑定关系结构化与旧链路退役范围 |
| Flow 结果边 `action` 退役 | [执行与回滚手册](flow-edge-action-retirement-runbook.md) | 阶段 1/2 退役步骤、离线摘要重算与回滚边界 |
| Flow WAITING 结果契约退役 | [执行与回滚手册](flow-waiting-outcome-retirement-runbook.md) | WAITING 契约退役的停服窗口步骤、校验与回滚 |
| WebAuthn ceremony 契约收敛 | [切换说明](webauthn-ceremony-contract-cutover.md) | Passkey ceremony 契约收敛的发布与验收边界 |
| 持久化边界参考图 | [iam-persistence-boundaries.drawio](../diagrams/iam-persistence-boundaries.drawio) | IAM 持久化边界示意（配合 ADR-0009 阅读） |
| **认证产品线执行计划（总览）** | [执行计划](execution-plan-20260923.md) | 评审结论与在办任务的执行视图：立即执行项、环境就绪后执行项、需外部输入项（ADR/roadmap 签署、性能基线、产品阈值）与依赖总表；各工作流细则见对应专项文档 |
| SparkIAM 与 Apollo Parity | [执行清单](spark-iam-apollo-parity-20260905.md) | 与既有认证服务的行为对齐证据：本地 E1 已通过，目标环境协议、BFF、租户、观测、性能和回滚证据待补 |
| Apollo Auth SDK 数据保护对接 | [实施计划](apollo-auth-sdk-protected-data-adaptation.md) · [消费方清单](apollo-auth-sdk-protected-data-consumer-inventory.md) | 面向 quota、dataflow、purchase 的组织与敏感字段调用：批量组织快照与显式 Reveal（`ProtectedFieldRevealApplicationService` + 审计）已实现；通知 Action API、消费方本地明文治理与 SDK 兼容确认待排期 |
| 数据保护适配基线盘点 | [阶段 0 基线](data-protection-adapter-baseline.md) | 拆分时的依赖与调用盘点（Embedded Bean、写入口、投影持久化、`apollo-auth` 消费边界）；仅作改造对照，不代表当前进度 |
| **Administration SDK 标准收敛与旧消费方专有适配清理（评估阶段）** | [评估与设计（历史决策记录）](administration-sdk-standard-convergence-20261014.md) | **历史评估（2026-10-14）**；后续实施状态见下一行。评估内容覆盖 `integrations` 现状、不合理契约、处置清单、消费方变更与标准数据面 SDK 设计 |
| **Administration SDK 收敛实施（S1/令牌面/揭示面/上下文与错误码/装配与运行时契约）** | [评估与设计（含 §实施状态 2026-10-15）](administration-sdk-standard-convergence-20261014.md) · [运行时契约](../deploy/administration-sdk-runtime-contract.md) | **已实施（2026-10-15，本地验证）**；死代码清理、令牌面退役（D3）、揭示面调用方改服务端派生、InvocationContext 绑定下沉 starter、Dubbo 错误码集中注册、`administration-client-dubbo` 自带装配、provider/consumer 运行时前提成文。对端（`apollo-iam-server`）已删除手工 bind 与 mock 身份来源，`/admin/**` 改由 BFF 会话解析；目标环境调用量确认与准入扩面仍待办 |
| **企业（Enterprise）功能面退役** | [退役计划](enterprise-capability-retirement-plan-20261015.md) | **退役决策已确认（2026-10-15），执行待排期**；`spark-iam-server` 不再支持 enterprise 宽功能面，**表范围最终为仅保留 `sys_enterprise` 与 `sys_enterprise_ca`**，其余三张企业表随功能面退役；不再交付企业读取面，§1.7 最小只读契约取消；本服务不再承担企业登记/认证绑定/CA 绑定写入；`apollo-user-web` 同批下线为外部依赖 |
| 开发/测试演练 | [演练计划](dev-test-rehearsal-plan-20260923.md) · [演练证据](dev-test-rehearsal-evidence-20260923.md) | dev/test 环境演练安排与留证；引用的是已废弃的旧脚本编号，按新脚本口径复用时需重写 |
| **多部署前端落点与部署级配置契约** | [实施方案](multi-frontend-landing-and-deployment-contract-plan-20261010.md) · [部署视图](../diagrams/multi-frontend-deployment-20261010.drawio) · [解析流程](../diagrams/multi-frontend-interaction-page-routing.drawio) | **Implemented-in-repo（2026-10-10）；dev 发布与目标环境验收待回填**；**只负责页面落点与部署契约**，多租户语义与验收归「租户认证与管理端边界改造」（见其 §1.4 分工）。配置契约收敛为 `apollo.deployment` 三属性；绑定仅租户级、fail-closed + 告警、`issuer` 与 `${browser-origin}` 同源且 issuer path 即授权服务上下文、管理台落点恒等于 `browser-origin`；形态为**多 origin**（两个前端分开发版、域名不一致），`master` 租户走 `spark-user-web`、业务租户走 `platform-web`；**Passkey 仅管理端提供**，无需改 `tenant_passkey_config`、无需重绑凭据；能力不进入多前端模型（权威为 `tenant_login_policy` 与 `VerificationCapabilityService`）。含 M0–M5 阶段、`0052` DDL 草案、验收与回滚 |
| **OIDC 客户端退出与管理端退出落点** | [专项计划](oidc-rp-initiated-logout-plan-20261009.md) | **已实现（本地，2026-10-09），环境验收待做**；SparkIAM 客户端退出能力、BFF 退出事务与回调、`/signed-out` 已落盘；真实 SSO / Token、配置登记与 PC/H5 资源隔离验收未完成 |
| **租户认证与管理端边界改造** | [实施计划](tenant-auth-management-boundary-plan-20261007.md) · [边界图](../diagrams/tenant-auth-management-boundary-20261007.drawio) | **本地实现与本地演练完成，环境发布/验收待做**；保留 `/api/bff/**` 契约、租户认证页请求模块隔离、注册/找回密码事务闭环、失效交互安全恢复与多租户多应用验收 |
| **平台 OSS 配置与文件上传** | [实施计划](oss-storage-file-upload-plan-20261006.md) | **部分实施**；O1–O2b 的 SQL / SDK / 治理与部分真实 RustFS 验收已完成；O3–O6 仍缺目标数据库、Nacos、三消费者、多实例、浏览器、供应商账号与上传链路验收 |
| **审计归档与历史查询** | [实施计划](audit-archive-history-query-plan-20261006.md) · [整体参考图](../diagrams/oss-storage-audit-archive-20261006.drawio) | **后置待启动**；OSS计划完成验收后开启，审计中心独立菜单、归档与异步历史查询 |
| **sparkzxl-oss 托管部署零静态配置（register: none）** | [交接稿](oss-register-none-managed-only-handoff-20261015.md) | **方案 A 已定稿设计（2026-10-15 §9），待授权执行**；目标仓库为相邻 `sparkzxl-framework/sparkzxl-oss`：新增 `RegisterMode.NONE` + 拒绝型 provider（3 个文件、构造器无需改动），保持 `2.0.1-SNAPSHOT` 不升版本；含执行顺序硬约束、测试矩阵、兼容性与安全约束；dev Nacos 当前为脱敏占位态（缓解，非根治） |
| Identity Provider 平台 | [落地执行计划](../architecture/identity-provider-platform/落地执行计划.md) | In Progress；统一 interaction callback、JustAuth 配置装配、绑定、密钥引用、OIDC client 基础和前端入口已有代码/本地测试证据。P0 正式验收、Definition/Adapter SPI、通用外部 OIDC、Secret 多版本、真实 IdP/目标库/灰度与旧链路退役仍未闭环；[原实现方案](identity-provider-platform.md)保留为设计输入 |
| 密码/CA 扩展授权生产验收 | [上线门禁](password-ca-extension-grant-production-validation.md) | 真实 client registration、Nacos、数据存储、协议冒烟、撤销和刷新验证 |
| 应用能力管理与授权服务器扩展 | [落地执行计划](../architecture/application-capability-management/落地执行计划.md) | In Progress；P1-P5 代码与本地验证完成。P5 已落地 `/tenant/:tenant/auth/*`、interaction 页面 URL resolver、`tenant_login_policy` 与租户“登录与账号”配置页、注册/忘记密码/记住我策略控制，并删除旧应用登录策略运行时链路；旧策略表已在存量库删除，最终态不创建且无需清理。BFF master 与普通 OIDC Client 一次性分流，旧 `/oauth/*` 认证入口下线。剩余容量基线、事件保留启用、目标库 0013/0014 直接初始化演练与执行、端到端授权回归、生产配置、备份恢复、灰度稳定与 08 稳定期清理；Nacos 继续保留部署默认值、硬上限和基础设施配置 |
| 租户认证页品牌与样式定制 | [设计方案](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md) | **已批准（2026-09-23）**；在 P5 租户认证页上规划租户级 Logo、文案、色彩、布局、背景和页脚配置。样式配置与 `tenant_login_policy` 分离，只允许受限 Token 和平台内置布局，发布为不可变版本；企业模板包与外部企业认证页仅作长期预留，本次不交付；不开放任意 HTML/CSS/JS，不改变 OAuth/OIDC 协议流 |
| 默认 Flow 与租户自定义 Flow 独立管理 | [实施计划](flow-default-and-tenant-custom-management.md) | In Progress；P1-P5 的 SparkIAM 契约、V2 数据模型/SQL、管理后端、运行时解析与前端代码已存在并有本地测试。P6 停机重建、目标库执行、备份/回滚演练、核心认证 E2E 与 P7 稳定期收尾未完成；旧 Flow 表与 09-13 SQL 仍按无兼容重建门禁执行 |
| Passkey 与附加验证接入 | [实施计划](passkey-2fa-mfa-implementation-plan.md) · [实施记录](passkey-2fa-mfa-implementation-record.md) | **已实施（本地，见实施记录）；发布与真机验收待完成**。以 `AuthenticationMethod` 统一 PASSWORD / PASSKEY / SOCIAL，以 `VerificationMethod` 隔离 TOTP / SMS OTP / 恢复码；OAuth Grant 与认证方法分离，Flow 采用通用 Task + Registry，WebAuthn 使用 Yubico `java-webauthn-server` 并隔离在 `iam-webauthn`；`iam-authentication`、原子 challenge、Apollo 存储与前端适配、旧 `MfaTask` 和应用策略切换已落盘 |
| **Passkey 与附加验证发布文档（注意事项 + 实施步骤）** | [发布文档](../deploy/passkey-2fa-mfa-release-plan-20260923.md) | **Active（2026-09-23）**；开发环境：配置已发布、应用已发布并验证（2026-10-15 用户确认）；测试环境：应用已发布，登录/终态待回填；SQL 以实际环境只读核对与 `scripts/sql/v1/execution-manifest.json` 为准；生产待排期 |
| SparkIAM 产品化扩展与治理 | [总体实施计划](spark-iam-productization-roadmap.md) | In Progress，实现先于外部门禁推进；ST0 evidence package 完成，ST1/KT1/ST2 均有本地代码与测试记录，但 ADR 签署、不可变 candidate、真实性能基线、目标库、多节点、真实客户端/IdP 和生产告警等发布证据未闭环。M1 与发布包 A/B 未完成 |
| SparkIAM 产品化 ST0 基线与决策门禁 | [ST0 基线报告](spark-iam-productization-st0-baseline.md) | ST0 evidence package complete，本地可处理阻塞项已清零；冻结四条上下文链路、控制面 BFF 链路、安全规则、跨仓库兼容、测试基线、性能待测量、高价值安全事件、WP 就绪记录和 ADR/外部证据门禁；包含 BFF master 租户 + userType=master 切换修复、Token TTL fail-closed、correlation 统一和可重复 Java 8 headless 测试命令。CI 不作为 ST0 门禁。ST1 仅剩 ADR 签署、可追溯候选 artifact 与真实性能基线，不提前实现 ST1 构件 |
| SparkIAM 产品化 ST1 开工门禁复查 | [ST1 门禁复查记录](spark-iam-productization-st1-gate-check-20260815.md) | 2026-08-15 复查确认：本地 SparkIAM candidate 已按确认 SHA 构建且 SHA-256 清单全量通过，但仍未上传不可变仓库；ADR-01/02/04 签署与真实性能基线仍缺失。ST1 保持 NOT STARTED，不进入生产代码实现 |
| **SparkIAM 产品化 ST1 门禁决策** | [门禁决策记录](spark-iam-productization-st1-gate-decision-20261015.md) | **条件开工（2026-10-15）**；ADR 由 admin 记录批准，本地 candidate 作为 ST1 开发基线，真实性能先用临时合成基线的替代口径；不可变制品、生产性能与发布包 A/B 继续作为发布门禁 |
| SparkIAM 产品化 ST1 最小闭环实施 | [ST1 实施记录](spark-iam-productization-st1-implementation-20260815.md) | 2026-08-15 按用户“功能先实现”授权完成 SecurityDomainRef、最小 ProtocolPolicy SPI、Apollo 四链路灰度接入、PKCE/private_key_jwt/扩展 Grant 策略、allowlist、影子模式、fail-closed 与兼容测试；外部门禁仍未闭环，发布包 A 条件未满足 |
| SparkIAM 产品化 KT1 密钥轮换 MVP | [KT1 实施记录](spark-iam-productization-kt1-implementation-20260815.md) | 2026-08-15 完成通用 Managed Signing Key 状态机、文件快照 Provider、刷新通知、旧 JWK Source 兼容适配及轮换回退契约；Apollo 控制面、KMS/Vault/HSM、生产演练和 ST2 审计不在本次范围 |
| SparkIAM KT1 Apollo 受管签名密钥生命周期 | [Apollo 生命周期记录](spark-iam-productization-kt1-apollo-lifecycle-20260815.md) | 2026-08-15 完成 `sys_iam_sign_key` 条件状态机、平台管理 API、事务审计、受限文件校验、默认关闭的运行时 Provider 与平台管理前端；生产 RBAC 证据、数据库/多节点演练和 KMS/Vault/HSM 仍待完成 |
| SparkIAM KT1 Apollo 签名密钥运维 | [运维 Runbook](spark-iam-productization-kt1-signing-key-runbook-20260815.md) | Active；约束首次启用、DDL 验证、受限文件准备、常规轮换、受控回滚、撤销、多节点刷新、孤立文件清理、审计检查和旧模式回退；目标数据库、双节点和 RBAC 证据待环境归档 |
| SparkIAM 产品化 ST2 安全审计基础设施 | [ST2 基础设施记录](spark-iam-productization-st2-audit-foundation-20260815.md) | 2026-08-16 完成版本化安全审计 schema、独立事务 Outbox、幂等本地审计存储、重试/死信/超时认领恢复、低基数指标、MySQL/KingbaseES DDL、本地 HTTP 合同/兼容矩阵、受管 Key 状态事件与 BFF 允许/拒绝切换审计 ingress；CI 阻断、目标数据库执行、多节点演练、真实客户端/IdP 验收和生产告警路由仍待完成 |
| SparkIAM ST2 安全审计证据核对 | [证据核对表](spark-iam-productization-st2-evidence-checklist-20260816.md) | Active；区分本地代码/测试、一次性真实数据库验证和目标环境发布证据，维护高价值事件矩阵、可靠性边界、MySQL/KingbaseES 验证状态和 M1 缺口 |
| 部署可信域统一与 Passkey RP 配置落库 | [实施计划](passkey-rp-config-and-trusted-domain-plan.md)、[发布 Runbook](../deploy/passkey-rp-config-and-trusted-domain-runbook-20260918.md)、[0035 门禁单](../deploy/passkey-rp-config-and-trusted-domain-0035-gate-checklist.md) | In Progress；代码与本地回归已完成（见实施计划第 8 章）：RP 配置按租户一行落库并成为 DB 唯一来源，以 `web-issuer` 为唯一部署主域派生 http 例外、RP 合法性上限与 issuer 一致性校验，部署域绑定收敛到 `DeploymentTrustedDomains` + 只读 `DeploymentIssuerAddresses`；运维中心新增配置漂移体检与一次性修复页面（scan/dry-run/apply）；准入 `redirect_uri` 校验按授权方式收敛；provisioning 只对含授权码的 client 写回调字段；`site_domain` 直接删列并按「增量脚本 → 全量发版 → 删列脚本」三步执行。目标环境仍需按 Runbook 完成 Nacos 三项变更（含 `provider-id` 去环境后缀）、0034/0035 执行、全量发版与真机灰度验收 |

| 动态属性数据保护（ORGANIZATION） | [实施计划](dynamic-protected-attributes-implementation-plan.md) | **能力已整体移除（2026-10-14）**；组织相关数据保护按业务决策全部下线：JSON 目录与 PolicyBinding 已删除，目录/协调器/查询服务/遮蔽器及组织属性受保护读写与揭示路径已移除，组织属性回落普通 EAV 读写；文档保留为后续重新引入时的参考 |
| minimum_acr 灰度验证与受保护数据收口 | [实施计划](minimum-acr-and-protected-data-closure-plan.md) | **已收口（2026-10-14/15 回填）**；工作流 A 已关闭：master 不配置 `minimum_acr_value`；工作流 B 按部分实施收口并另行排期；工作流 C 随组织动态属性保护整体移除而终止。D-8、恢复码文件下载与 T-33 Jackson 核查已完成，T-03 等待完整 Kingbase 库脚本 |
| **IAM 准入与 PAR（三方 PAR-only）** | [宿主实施计划](iam-admission-par-host-plan-20261013.md) · [受信内部内省实施计划](par-trusted-introspection-plan-20261014.md) | **部分实施**：受信内部内省 T1–T3 / R-04 已实现并默认关闭；PAR 宿主 S0–S8 与内省 T4–T8 待办；客户端侧 F1/F4/F6 已实现，F2/F3/F5/F7 待办。宿主仍将提供 `/oauth/par` 与 `request_uri` 生命周期、Discovery 与 `/authorize` 消费；强制范围用 RFC 9126 两级开关（AS 级 discovery + 客户端级 client metadata，客户端级落 `sys_application_client_policy` 新增列，缺行回落 `false`）；**两个第一方 BFF 也必须支持 PAR**（复用框架客户端，B1）。客户端能力见 [`spark-iam` 计划](../../../spark-iam/docs/implementation-plans/par-and-client-protocol-capability-plan-20261013.md) |
| **协议面能力与 Token 受众绑定** | [设计计划](protocol-plane-token-binding-plan-20261015.md) | **待实现评审**；修正旧 D-07 口径：JWKS/Discovery 按 issuer/协议 capability 静态启用，不按调用方动态 404；JWT access token 强制 resource/audience 绑定；introspection 保持 confidential client、范围化授权与 fail-closed inactive。计划同时定义 `apollo-iam-server` 的 `apollo-projected`、`standard-jwt-oidc`、`opaque-introspection-only` 三种接入 profile |
| **SparkIAM 双仓库总体实施方案** | [总体实施方案](spark-iam-overall-implementation-plan-20261015.md) | **执行计划（2026-10-15）**；覆盖 `spark-iam` 与 `spark-iam-server`，并纳入 `oss.register: none` 的 `sparkzxl-oss` 框架侧与消费侧落地；按 WS0–WS9 收敛应用 profile、协议客户端、PAR 宿主（含第一方 BFF PAR 专项）、受信内省、协议面/受众绑定、收敛硬化、发布验收、OSS 托管零静态配置及配置/使用步骤/机制图示交付；明确排除其他宿主代码、Kingbase/目标库脚本与真机/多实例当前门禁 |

新方案应放入本目录，或在现有主题目录中建立独立方案文件后在此登记。方案完成时，取消活跃登记，并将可长期复用的设计结论、边界和流程同步到知识库。

> **2026-10-15 登记**：受信内部内省的框架端口与宿主范围策略（计划 T1–T3）已实现并默认关闭，
> 代码落点、配置键、回滚方式、验证证据与未闭环项见
> [受信内部内省：框架端口与宿主范围策略实施记录](introspection-scope-policy-implementation-20261015.md)。
