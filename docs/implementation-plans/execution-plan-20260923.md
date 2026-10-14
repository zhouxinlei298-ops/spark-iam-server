# 认证产品线执行计划（2026-09-23 评审落地）

- 日期：2026-09-23
- 来源：本日评审结论（决策人 admin）与随后的一致性核实
- 覆盖仓库：`apollo-user-center`、`apollo-user-web`、`apollo-data-protection`、`spark-iam`
- 定位：**执行视图**——把本次评审的全部结论与在办任务按执行窗口与依赖编排为可执行清单
- 配套文档：
  - [minimum-acr-and-protected-data-closure-plan.md](minimum-acr-and-protected-data-closure-plan.md)：工作流 A/B/C 的详细步骤（`minimum_acr` 灰度、SDK 计划收口、动态属性收口）
  - spark-iam `docs/plans/2026-09-14-overall-implementation-task-list.md`：**任务台账**（T-xx / D-xx 编号、证据与决策记录）
  - 两者互为引用：本文负责"什么时候做什么、依赖什么"，台账负责"给个编号、留个证据"

状态取值：待执行 / 进行中 / 已完成 / 已关闭 / 阻塞。完成一项后更新本文件并回填对应专项文档。

---

## 1. 立即执行（无外部依赖）

| # | 工作流 | 动作 | 验收 | 规模 |
| --- | --- | --- | --- | --- |
| I-1 | 恢复码文件下载（本次评审新增需求） | 恢复码生成结果提供「下载为文件」选项；明文仍只在本次响应返回一次，文件不引入服务端额外信息 | 生成后可下载；前端测试覆盖 | 前端为主，小 |
| I-2 | D-8 退役清理 | 删除 apollo 侧保留的 scope 级 `min_acr` 下限与「可信设备跳过」契约与适配器，登记退役 | 引用清零；`PhaseZeroArchitectureBaselineTest` 等架构基线通过 | 后端，小 |
| I-3 | T-33 Jackson 核查 | 核查是否为 `jackson-databind/core 2.13.5` 启用多态反序列化（`DefaultTyping` 等）、7 条告警路径是否可达 | 核查结论留档；确认不可达即闭环（无需覆写版本） | 核查，小 |
| I-4 | 安全活动审计（统一事件模型） | 复用已上线的 Security Audit Outbox（事务 Outbox + 幂等存储 + 死信重试）承载安全活动事件；事件正文脱敏 | 事件入库可检索、无敏感原文；测试覆盖 | 后端，中 |
| I-5 | 完整会话中心 | SSO 会话列表 + 「退出所有登录」编排（BFF 会话管理已实现，补齐 SSO 侧列表与统一退出） | 页面可用；撤销后续请求失效 | 前后端，中 |
| I-6 | 通知偏好 | 用户级通知偏好配置与读取 | 配置生效并持久化 | 前后端，中 |
| I-7 | 响应契约配套图表 | 按计划标注补齐 `.drawio` 源文件（用户需要预览时同时出 SVG/PNG） | 图表入库并被计划引用 | 文档，小 |
| I-8 | 演练清单 USB 口径 | `docs/deploy/passkey-2fa-mfa-rehearsal-checklist.md` 阶段 9 的 USB 验收项标注本期跳过，与 T-26 一致 | 清单与决策一致 | 文档，小 |
| I-9 | `ORGANIZATION_ID_NUMBER` 常量处置 | 核对引用面后清理，或登记为预留并在注释说明排除原因 | 无悬空常量或已注明 | 后端，小 |

> 前端工作（I-1、I-5、I-6）动手前注意：`apollo-user-web` 工作树当前可能停在 `workflow-bpmnjs` 分支，实施前先 `git checkout feat-passkey`（本地该分支领先 origin 12 个提交）。

### 1.1 执行状态回填（2026-09-23）

| # | 状态 | 结果与证据 |
| --- | --- | --- |
| I-1 | **已完成** | `apollo-user-web` 在恢复码一次性响应结果上提供客户端下载；不新增服务端端点、不重新生成明文。`recovery-code-file.spec.ts` 4 个用例通过，`pnpm type-check` 通过。浏览器点击下载为未验证项 |
| I-2 | **已完成** | Apollo 侧 scope 级 `min_acr`、可信设备跳过契约、快照与适配器已删除；可信设备管理/撤销保留。运行时符号检索清零，`PhaseZeroArchitectureBaselineTest` 与相关定向测试合计 29 个用例通过 |
| I-3 | **已完成** | 结论见 spark-iam `docs/security/jackson-2-13-5-polymorphic-path-review-2026-09-23.md`。存在内部/受限多态入口；未发现 7 条告警对应的外部 HTTP 直达路径，本次不覆写版本。Apollo 宽松 Redis 多态序列化登记为独立加固项 |
| I-4 | **已完成（本次选择项）** | 新增 `SecurityActivityAuditPublisher` 并接入 TOTP/SMS 绑定确认、凭据禁用、恢复码生成/撤销；复用 SparkIAM 审计事件模型与 Security Audit Outbox，事件正文使用 HMAC 引用且不含敏感原文。发布器只保留 `ObjectProvider` 单一构造，定向测试 31 个用例通过。真实数据库检索、Redis 投递和浏览器链路未验证 |
| I-5 | 待执行 | 本次按产品优先级选择 I-4，未实施 |
| I-6 | 待执行 | 本次按产品优先级选择 I-4，未实施 |
| I-7 | **已完成** | spark-iam 新增 `docs/diagrams/response-contract-convergence.drawio` 并由响应契约计划引用；`xmllint --noout` 校验通过。未额外生成 SVG/PNG 预览件 |
| I-8 | **已完成** | 演练清单已核实保留 USB/FIDO2 本期跳过口径，并补充与 SparkIAM T-26 `DEFERRED` 的对应说明 |
| I-9 | **已完成** | `ORGANIZATION_ID_NUMBER` 登记为历史迁移识别/隔离预留；ORGANIZATION 生效范围为 3 个字段，禁止新增 PolicyBinding 和写入入口。迁移解析器改用常量，相关 2 个用例通过 |

## 2. 环境就绪后执行（开发测试环境已切换）

| # | 工作流 | 动作 | 前置 |
| --- | --- | --- | --- |
| ~~E-1~~ | ~~`minimum_acr` 灰度验证~~ **已关闭（2026-09-23 决策）** | master **不配置** `minimum_acr_value`：生产存在经堡垒机、VPN 访问的场景，交互式附加验证可能无法触发/完成，故不强制最低认证强度。allowlist 保持为空，`acr_loa_map` 与之共用开关同样不生效；机制保留备用，未来若对特定客户端启用可按 closure plan 工作流 A 步骤执行 | — |
| E-2 | Flow SQL 台账执行 | 按 `scripts/sql/README.md` 门禁执行：0015（稳定期清理）、0020（Passkey cutover，**不可回滚**）、0032、0034/0035、0036（删 action 列）、0037（只读预检） | 维护窗口、备份可恢复、前置门禁清零 |
| E-3 | Passkey 发布演练 | 按演练清单阶段 0–11 全量执行出 Go/No-Go；RP 配置 runbook（Nacos 三项变更 + 0034/0035 + 真机灰度）；补 09-19 修复后的浏览器复测 | 影子环境、Nacos 写权限 |
| E-4 | 社交登录生产迁移 | BinHub 停流备份窗口：绑定回填 → username 归一化 → 新运行时发布验收 → legacy cleanup；随后阶段 7 按 `public_id` 灰度、阶段 8 退役 | 停流窗口、真实第三方回调可用 |
| E-5 | 密码/CA 扩展授权生产验收 | 真实 client registration、Nacos、数据存储、协议冒烟、撤销与刷新验证 | 目标环境、客户端登记 |
| E-6 | Apollo 集成环境 parity（E3） | G0–G4 批次证据：基础协议、身份交互、BFF、性能与回滚演练；观测告警路由与回滚资源 | 目标环境、Apollo Web 构建号记录 |
| E-7 | Flow 默认与租户自定义 P6/P7 | P6 停机重建（冻结写入、V2 SQL、验证五类默认 Flow、回滚演练）；P7 一周期观察与旧表旧引用清零 | 维护窗口、备份与回滚演练 |
| E-8 | 应用能力管理发布门禁 | 容量基线、真实 Redis 压测、SMTP 演练、0013/0014 目标库执行、端到端授权回归、稳定期 08 清理 | 目标环境、Redis 实例 |
| E-9 | Boot3 兼容线 Phase 7 | 真实浏览器联调、真实 Redis 双节点运行时验收、发布验收（`spark-iam-boot3-bom` 与 Boot3 starter） | JDK 21、双节点环境 |

### 2.1 执行状态回填（2026-09-23，演练 R0–R8）

证据文档：[dev-test-rehearsal-evidence-20260923.md](dev-test-rehearsal-evidence-20260923.md)；真实环境执行清单原为 `docs/deploy/real-env-0039-execution-checklist-20260923.md`，该旧脚本执行清单已废弃，现以 `scripts/sql/v1/execution-manifest.json` 为准。

| # | 状态 | 结果与证据 |
| --- | --- | --- |
| E-2 | **演练完成，真实环境待人工执行** | `127.0.0.1:3340` 演练库（dev/test 同构 0019 起点）：0020–0038 共 19 个脚本**逐步**执行全绿，随后从源转储重导干净基线**一次性回归 0020–0038 全绿**（两库均 106 张表），schema 快照已归档并由后续清理移除。过程中修正 1 处真实缺陷：`0036` 的 `information_schema.VIEW_TABLE_USAGE` 在 MySQL 5.7 不存在（ERROR 1109），改用 `information_schema.VIEWS` 文本匹配重试通过。真实环境执行清单已产出，**真实库未触碰** |
| E-3 | **本地运行期子集验证；发布演练未执行** | local profile 启动 `apollo-user-center.jar` 成功（`deployment trusted domain verified: primaryHost=localhost`、Tomcat 8701、Dubbo 绑定 data-protection provider）；discovery/JWKS/health 200 且 `db/redis/nacos/sentinel` 全 UP；`/oauth/authorize` 合法 PKCE → 302 交互页，`plain` PKCE 与 `redirect_uri` 不匹配均被拒。**未做**：影子环境发布、阶段 3/5/8/10/11、真机复测 |

## 3. 需外部输入或签署后执行

| # | 事项 | 需要的输入 | 动作 |
| --- | --- | --- | --- |
| X-1 | ADR-01/02/04 签署 | 架构 / 产品 / 安全 / 运维 SRE / DBA（决策人 admin 已批准） | 记录签署时间、范围或等效替代决策；解锁 ST1 |
| X-2 | 产品化 roadmap §16 九项签署 | 随开发测试环境切换 | 逐项确认/冻结并记录 |
| X-3 | 真实性能基线 | 提供 `0001`–`0019` 完整库脚本 | 压测基线或接受替代基线；与 X-1 同为 ST1 开工门禁 |
| X-4 | Kingbase `0001`–`0038` 可行性 | 完整 Kingbase 实例库脚本（已承诺提供） | 静态可行性分析（替代 T-03 逐脚本实测） |
| X-5 | `0020`–`0038` SQL 演练计划 | X-4 结果 + 环境 | 评估并排期 |
| ~~X-6~~ | ~~`minimum_acr` 生产开启阈值~~ | **不再需要**（2026-09-23：master 不配置 `minimum_acr_value`，绑定率门槛随之取消） | — |
| X-7 | SDK 计划自然人证件号边界 | 产品 | 确认 `自然人证件号 idNumber` 响应语义是否一并排除（与 ORGANIZATION 动态属性 idNumber 是不同语境，详见 §5） |
| X-8 | Identity Provider 平台推进 | 联合评审 | 23 项中 P1–P5 大部分未开始（P6-T3 旧 callback 退役进行中），需排期与 owner |
| X-9 | 租户认证页品牌定制实施 | 已批准（2026-09-23） | 按设计方案排期实施（后端已部分落地：0016 建表 + 运行时读取） |

## 4. 真机 / 设备类

| # | 事项 | 前置 |
| --- | --- | --- |
| D-1 | T-15 D5/D6/D7 真机行为（未绑定引导、切换器、Conditional UI） | 浏览器 + 测试账号 |
| D-2 | T-16 `ON_HIGH_ACR` 真机触发（当前策略均 `enabled=0`） | 策略启用 |
| D-3 | T-17 `mfa-strong` 真机（Passkey 第二因素） | HTTPS origin + 真机 |
| D-4 | T-21 核心认证回归（演练清单阶段 6） | 演练环境 |
| D-5 | T-22 真实设备验收（macOS/iPhone/Windows/Android） | 设备 |
| D-6 | T-24 多节点并发验证（challenge claim、恢复码并发、signCount 乐观锁） | 多实例环境 |
| D-7 | T-25 Passkey 平台认证器 + 跨设备 hybrid 端到端 | 设备 + HTTPS |
| D-8 | Flow 端态 B2 多节点联调（lease 竞争 / 崩溃恢复） | 多节点环境 |
| D-9 | Flow 端态 B2.1 真实浏览器 attestation/assertion 联调 | 真机 |
| D-10 | Flow 端态 B3 ID Token / 内省字段双库实测 | 环境（`acr=mfa` 已在 §9.20 真机验证） |
| D-11 | 会话管理页真实浏览器多设备实测（用户设置遗留） | 浏览器 + 多设备 |

> USB/FIDO2（T-26）维持不做：暂无真实 USB 来源，演练清单阶段 9 相应跳过（见 I-8）。

### 4.1 真机/设备项状态回填（2026-09-23，演练 R6）

| # | 状态 | 说明 |
| --- | --- | --- |
| D-1（T-15 未绑定引导、切换器、Conditional UI） | **未验证** | 本轮仅取得 API 级证据（`/oauth/authorize` 302 到 `http://localhost:3000/tenant/master/auth/login?interaction_id=…`），无浏览器交互录制 |
| D-2（T-16 `ON_HIGH_ACR` 真机触发） | **未验证** | 需启用策略 + 真机；且 master 已定边界不配置 `minimum_acr_value` |
| D-3（T-17 `mfa-strong` Passkey 第二因素） | **未验证** | 需 HTTPS origin + 真机；本轮全部证据来自 `http://localhost`，不得作为验收依据 |
| D-5（T-22 真实设备验收 macOS/iPhone/Windows/Android） | **未验证** | 无设备、无截图、无型号/OS/浏览器记录；诚实记录为「未验证」 |

## 5. 本次评审已闭环的事项

| 事项 | 结论 |
| --- | --- |
| `minimum_acr` 是否配置 | **不配置**（2026-09-23）：master 不设 `minimum_acr_value`，生产存在经堡垒机、VPN 访问的场景，交互式附加验证可能无法触发/完成；allowlist 保持为空，机制保留备用（E-1、X-6 随之关闭） |
| Passkey 计划 §17 六项 | 定稿：Yubico 锁定 2.9.0；SMS 可选非高 assurance、TOTP 优先；恢复路径以多 Passkey/恢复码优先并支持文件下载；社交 Handler 边界确认；Passkey Token Grant 不做；原生 App 延后 |
| D-8 scope 级 `min_acr` 与「可信设备跳过」 | **删除**（落地为 I-2） |
| D-5 USB 安全密钥 | 暂无真实来源，维持不做 |
| D-6 CI 权限 | 不需要 → T-04（缓存失效挂流水线）、T-36（OSV 接 CI）关闭 |
| T-35 / T-34 | 均已完成（§17 定稿、seed 摘要演进对照表） |
| 重复代码修复方案（2026-09-08） | 核实 P0-1、P1-1～P1-5、P2-1 已全部实施，文档已回填 |
| 联合重构总纲（2026-09-04） | **已归档**：核心内容由响应契约收敛（阶段 0–6）与 Flow 契约收敛（P0–P2）交付 |
| Apollo Auth SDK 数据保护计划 | 改判「部分实施」：批量组织快照与显式 Reveal 已实现（closure plan §3） |
| 动态属性保护（ORGANIZATION） | 改判「已实现、待启用核对」；`idNumber` 确认不做，口径已统一为 3 个字段（closure plan §4） |
| 用户自助新增社交绑定 | **不做**（登录本身已有社交登录链路）；已实现的绑定列表与解绑保留 |
| 用户设置 P0/P1 及 UI 微调 | 已完成并提交 |
| 租户认证页品牌定制 | **批准**（落地为 X-9） |

## 6. 依赖与阻塞总表

| 阻塞点 | 影响的工作流 | 解除条件 |
| --- | --- | --- |
| 影子环境 | E-3、E-7、D-4 | 发布负责人 + DBA 提供环境形态与时间 |
| 维护窗口 | E-2、E-4、E-7 | 备份可恢复 + 人工审批 |
| Kingbase 实例脚本 | X-4 → X-5 | 提供 `0001`–`0038` 完整脚本 |
| ADR/roadmap 签署 | X-1、X-2 → ST1/ST2 后续 | 五个角色签署或等效替代决策 |
| `0001`–`0019` 库脚本 | X-3 | 提供后压测/接受基线 |
| 产品边界确认 | X-7 | 确认 SDK 计划自然人证件号场景是否一并排除 |
| 真机与设备 | D-1～D-11 | 设备来源与 HTTPS 环境 |

## 7. 执行顺序建议

1. **立即**：I-2（D-8 清理）、I-3（Jackson 核查）——两项都能在一天内闭环，且 I-3 结论会决定是否产生跨模块改动。
2. **并行启动签署与输入类**：X-1、X-2（今天随环境切换）、X-3、X-4 的脚本索取——这些是长链路，越早启动越好；X-1/X-3 同时解锁 ST1。
3. **开发类**：I-1（恢复码下载，小且明确）→ I-4/I-5/I-6（会话中心与审计，按产品优先级取一）→ I-7/I-8/I-9（文档与清理收尾）。
4. **环境类**：E-2/E-9（目标环境与 JDK 21 就绪后）→ 其余按维护窗口分批。（E-1 已关闭：master 不配置 `minimum_acr_value`。）
5. **决策类**：X-7（SDK 计划自然人证件号边界）需要产品确认以收口 SDK 计划，建议与签署类同批处理。

## 8. 部署形态约束（2026-09-23 补充）

**约束**：`apollo-user-center` 会部署在**不在互联网访问环境下**，且**可能没有域名**（按 IP 或内网主机名访问）。生产另有经**堡垒机、VPN** 访问的场景。

### 8.1 已具备的内网适配机制

- **部署可信域**：`DeploymentTrustedDomains` 主域（`web-issuer`）为唯一权威来源；`apollo.authorization-server.issuer`、SparkIAM web issuer、`plain-http-hosts` 派生值均纳入启动一致性校验（`ApolloDeploymentTrustedDomainValidator`）。
- **http 例外**：`allowedPlainHttpRedirectHosts()` 只放行 loopback 与显式例外名单；https redirect_uri 保持放行。
- **内网回环基址**：`server-internal-base-uri: http://127.0.0.1:${server.port}` 供服务端调用，不参与可信域校验、不出现在对外元数据。
- **现状证据**：库中已存在集群内网形态的 `redirect_uri`（如 `http://apollo-user-web.apollo-test.svc.cluster.local/api/bff/callback`），即内网访问形态已在用。

### 8.2 受约束影响的能力

| 能力 | 在无互联网 / 无域名的环境下 | 说明 |
| --- | --- | --- |
| **Passkey / WebAuthn** | **不可用**（按 IP 访问或 plain http 时） | WebAuthn 要求安全上下文（HTTPS 或 localhost），且 RP ID 不能是 IP 地址。存在内网域名 + HTTPS 时可用 |
| 社交登录 | 不适用 | 回调依赖第三方互联网可达；`SocialCallbackUriFactory` 还要求 issuer 为 HTTPS 或 localhost |
| 密码 / TOTP / 恢复码 | 可用 | 不依赖外网（TOTP 依赖时间同步，短信验证需短信网关） |
| BFF 会话 | 需配置调整 | `__Host-apollo-bff` 强制 Secure，`BffSessionCookieService` 对 `__Host-` 前缀且在非 secure 时**直接抛错**；plain http 需改用非 `__Host-` 的 Cookie 名 + `cookie-secure=false`（安全降级：失去 `__Host-` 的前缀保证） |
| `minimum_acr` 强制 | 已决定不启用 | 与堡垒机/VPN 约束一致（见 §5） |

### 8.3 待确认

1. 内网环境的实际访问形态：内网域名 + HTTPS，还是 plain http？这决定 Passkey 是否在该环境承诺可用。
2. 若必须用 plain http，是否接受改用非 `__Host-` Cookie 名的安全降级（并同步把内网主机加入 http 例外名单）。
3. Passkey 相关演练与真机验收（D-3、D-9、E-3）是否需要覆盖内网形态；当前演练清单假设 HTTPS origin。
4. 该环境是否需要纳入 §2 环境类工作流的执行顺序（例如是否与目标环境共用同一套 SQL 台账门禁）。
