# 审计修复与 Path 改造：中文实施计划（阶段、影响、目录与编号）

- 日期：2026-11-05
- 依据：`REPORT.md`、`../../implementation-plans/058-security-remediation-plan-20261105.md`（原 pending/0011）、`../../implementation-plans/059-path-migration-plan-20261105.md`（原 pending/0012）、`REQUEST-MODEL-BOUNDARIES.md`
- 状态：**规划稿，未修改代码**

---

## 1. 结论先行

1. **阶段拆分：5 个实施阶段 + 1 个独立授权阶段**（P0–P4 + S1）。不建议把 SDK、自服务、BFF、前端合成一个“大爆炸”阶段，也不建议拆到 8 个以上细碎阶段。
2. **目录：审计证据与执行计划分开放**。
   - 审计报告、证据、前端复核、请求模型边界：留在 `docs/security/ai-audit-20261104/`；
   - 两个执行计划（安全修复、Path 改造）：放 `docs/implementation-plans/pending/0011`、`0012`；
   - 0010 已执行并移入主目录 `053`（已执行记录）；pending 保留 0011/0012。
3. **编号：0011 = 安全修复计划，0012 = Path 改造计划**。不要给审计证据再编实施计划号；证据不是计划。
4. **对现有项目：无数据库变更、无协议变更；影响集中在路由映射、拦截器、BFF 代理、前端 API 路径和 SDK 消费方升级**。旧路径可保留一个版本做回滚，风险可控。

---

## 2. 阶段拆分（推荐 5 + 1）

| 阶段 | 内容 | 预计 | 依赖 | 退出条件 |
|---|---|---|---|---|
| P0 盘点与冻结 | 查 HTTP SDK 消费方 transport；统计旧路径流量；冻结新增 `/admin/api/v1/**`、`/admin/personal/**`；锁定路由基线 | 0.5–1 天 | 无 | 调用方清单、旧路径基线、回滚窗口确认 |
| P1 SDK 路径（A-23） | 8 个 SDK Controller + `AdministrationPaths.ROOT` → `/internal/api/v1/**`；新增 SDK 拦截器；旧路径别名；HTTP SDK 消费方升级 | 1–2 天 | P0 | 新旧路径都可用；SDK 负向测试通过 |
| P2 自服务路径（A-24 后端） | 9 个自服务 Controller → `/me/**`；`SelfServiceTenantPolicy` 改 `/me`；新增自服务拦截器；旧路径别名 | 1–2 天 | P0 | 新旧路径都可用；自服务负向测试通过 |
| P3 BFF 与前端切换 | BFF 新增 `/bff/me/**`；`BffResponseAssembler` 改 `/me/info`；`spark-user-web` 切 `/me/**`；控制台个人设置回归 | 1–2 天 | P2 | 个人设置全流程通过；旧路径流量下降 |
| P4 收窄与清理 | BFF `/bff/admin/**` console allowlist；删除旧 `@RequestMapping` 别名；旧路径 404；文档/测试清理 | 1–2 天 | P1/P2/P3 | `/admin/**` 纯 console；旧路径流量归零 |
| S1 console 授权（A-01） | `/admin/**` 全面 console resource + scope + `userType=master`；平台路径 `tenantId=master` | 1–2 天 | P4 | 非 master/无 resource 全部 403；BFF 主流程通过 |

### 为什么是 5 + 1，而不是 3 或 8

- **3 个阶段**（后端 / 前端 / 收尾）太大：SDK 与自服务的回滚面不同，出问题无法独立回退。
- **8 个以上阶段**（每个 Controller 一个）管理成本高，且路由基线/测试反复改动，收益低。
- **5 个阶段**刚好对应 5 个独立可回滚面：盘点、SDK、自服务、BFF/前端、收窄清理；A-01 是授权语义变更，必须独立于路径迁移，避免“路径 + 授权”同时变导致排障困难。

### 并行建议

- P1（SDK）与 P2（自服务）代码区域不同，可以在两个分支并行；但路由基线测试与 `SpringWebConfiguration` 会冲突，建议同一集成窗口合并，避免长期双分支漂移。
- P3 必须等 P2；P4 必须等 P1/P2/P3；S1 必须等 P4。

---

## 3. 对现有项目的影响

### 3.1 代码影响

| 区域 | 影响 | 量级 |
|---|---|---|
| `authorization-server` SDK 契约 | 8 个 Controller 映射 + `AdministrationPaths.ROOT` | 中 |
| `authorization-server` 自服务 | 9 个 Controller 映射 + `SelfServiceTenantPolicy` | 中 |
| 拦截器 | 新增 `IamSdkBearerInterceptor`、`IamSelfServiceInterceptor`；`IamAdminBearerInterceptor` 删自服务分支 | 中 |
| `user-web-bff` | 新增 `/bff/me/**` 代理与过滤器；`RestTemplateBffAdminApiClient`/`AdminApiProxyApplicationService` 路径校验；`BffResponseAssembler` 改 `/me/info` | 中高（BFF 是易漏点） |
| `spark-user-web` | 6 个 API 模块 + 个人设置页面 + `management-api.ts`/`http-client` + 测试 | 中 |
| SDK 消费方 | 仅 `transport=http` 的消费方升级 SDK 版本；Dubbo 不变 | 低 |
| 数据库 | **无 schema/数据迁移** | 无 |
| 协议 | **无 OAuth/OIDC 协议变更** | 无 |

### 3.2 行为影响

| 场景 | 影响 |
|---|---|
| 控制台管理 API | 不变；仍走 `/bff/admin/**` → `/admin/**`；P4 后 BFF 只放行 console 路径 |
| 控制台个人设置 | 从 `/admin/personal/**` 切到 `/me/**`；BFF 会话组装改用 `/me/info`；用户无感，但必须前后端同批 |
| HTTP SDK 消费方 | 路径由 SDK 内部切换；base URL 不变；必须升级 SDK 版本 |
| Dubbo SDK 消费方 | 无影响 |
| 普通用户自服务 | `/me/**` 只要求登录 + 身份租户，不检查 `userType`；行为比现在更明确 |
| 运维脚本直连 `/admin/**` | 只要使用 master 用户令牌 + console resource，行为不变；P4 后 BFF 代理不再通配 |
| 旧路径 | P1–P2 保留别名；P4 删除后 404；有流量监控与回滚窗口 |

### 3.3 测试影响

| 测试 | 影响 |
|---|---|
| 路由基线（`ControllerRouteBaselineArchitectureTest`/`PhaseZeroArchitectureBaselineTest`） | 必须更新；新增 `/me/**`、`/internal/api/v1/**`；删除 `/admin/api/v1/**`、`/admin/personal/**` |
| BFF 契约（`BffAdministrationPathContractTest`/`RestTemplateBffAdminApiClientTest`/`BffRuntimeConfigurationTest`） | 新增 `/bff/me/**`；console allowlist；`/me/info` |
| 前端 API spec | 6 个 API 模块路径断言更新 |
| 安全负向 | 新增 SDK/自服务/console 面边界用例 |
| E2E | 控制台登录、个人设置、改密、Passkey、社交绑定、登录日志 |

### 3.4 部署与回滚影响

- **发布顺序**：服务端（新路径 + 别名）→ SDK 消费方升级 → `spark-user-web` → 观察旧路径 → 删除别名。
- **数据库**：无变更，不需要备份/迁移窗口。
- **滚动发布**：BFF 与 AS 同进程；服务端先发，前端后发；双实例滚动时新旧路径同时可用。
- **回滚**：保留旧 `@RequestMapping` 别名与旧 SDK/前端版本一个窗口；回滚只改版本/配置，不改数据。
- **监控**：旧路径请求量、404 量、`/me/info` 失败率、SDK 错误率；P4 删除别名前必须归零。

### 3.5 风险等级

| 风险 | 等级 | 缓解 |
|---|---|---|
| `BffResponseAssembler` 漏改 `/me/info` → `/bff/session` 失败 | 高 | P3 同批改 + 测试 |
| 旧路径仍有外部调用 | 中 | P0 流量盘点；P4 前观察；保留窗口 |
| `apollo-platform` transport 未知 | 中 | P0 查 Nacos；http 则先升级 SDK |
| 头像/附件依赖 `/admin/file_chunk` | 中 | P0 确认；必要时 `/me` 自包含或明确限制 |
| 路由基线测试大面积失败 | 中 | 先改基线测试，再改 Controller |
| 安全边界在过渡期短暂放宽 | 低 | 旧路径只保留一个版本；P4 后立即 S1 |

### 3.6 安全影响

- 正向：`/admin/**` 纯 console；SDK 与自服务各自独立边界；`tenantId` 头不再被无条件信任。
- 过渡期：旧 `/admin/api/v1/**`、`/admin/personal/**` 仍按现有边界工作，A-01 的 console 判定必须等 P4 后执行，避免打断。
- 不新增公网暴露面；`/internal/api/v1/**`、`/me/**` 仍需网络限制。

---

## 4. 目录拆分与计划编号

### 4.1 现状

```text
docs/
├── security/ai-audit-20261104/        # 审计报告、证据、前端复核、请求模型边界
├── implementation-plans/
│   ├── README.md                       # 主目录 001–053
│   ├── 053-ai-adversarial-code-audit-20261104.md   # 原 pending 0010，已执行
│   └── pending/                        # pending 0001–0012（0010 已移出；0011/0012 已于 2026-11-15 迁出为 058/059）
│       ├── README.md
│       ├── 0011-security-remediation-plan-20261105.md   # 2026-11-15 迁出 → 058
│       └── 0012-path-migration-plan-20261105.md         # 2026-11-15 迁出 → 059
```

### 4.2 建议

| 内容 | 位置 | 理由 |
|---|---|---|
| 审计报告、findings、证据、前端复核、请求模型边界 | `docs/security/ai-audit-20261104/` | 一次性证据与结论，生命周期独立 |
| 安全修复计划 | `docs/implementation-plans/058-security-remediation-plan-20261105.md` | 实施计划；2026-11-15 实施完成后自 pending 迁出重编号（原 0011） |
| Path 改造计划 | `docs/implementation-plans/059-path-migration-plan-20261105.md` | 同上（原 0012）；与修复计划分开，便于独立排期 |
| 0010 审计计划 | 已移入主目录 `053-ai-adversarial-code-audit-20261104.md` | pending 规则是“未开工”；0010 已执行 |

### 4.3 是否需要“目录拆分”

- **不需要再拆更多目录**。审计证据、执行计划、请求模型边界已经是三类不同生命周期；再拆 `remediation/`、`path/`、`evidence/` 子目录会增加导航成本。
- **需要把执行计划从 `docs/security/` 移出**：`docs/security/` 适合放证据与结论，不适合作为实施计划的长期家；否则 pending/main 索引看不到它们。
- **0010 已移主目录 053**：它已执行，继续留在 pending 会违反 pending 规则；pending 保留 0011/0012 两个新计划。

### 4.4 编号建议

```text
0011-security-remediation-plan-20261105.md   # 安全修复总计划（A-01–A-25）
0012-path-migration-plan-20261105.md         # Path 改造计划（A-23/A-24/A-25）
```

- 两个计划都放 pending，因为均未开工；
- 开工后按主目录规则移入主目录，编号接 053 之后（054/055），并更新主索引；
- `0010` 移主目录 053 后，pending 的 0011/0012 不受影响；主目录下一个可用编号顺延。
- **实际落点（2026-11-15 更新）**：两计划实施完成迁出时主目录已占用至 057，最终编号为 **058**（安全修复）/ **059**（Path 改造）。

### 4.5 链接调整

移动后需要同步：

- `docs/security/ai-audit-20261104/README.md` → 执行计划改为 `../../implementation-plans/pending/0011-...`、`0012-...`；
- `0011-security-remediation-plan-20261105.md` → Path 计划的相对链接 `0012-path-migration-plan-20261105.md`；
- （2026-11-15 追记：上述链接当时已执行；两计划迁出 pending 重编号 058/059 后，本目录与全仓引用已再次同步为 058/059。）
- `docs/implementation-plans/pending/README.md` → 已新增 0011/0012 行，0010 已移出；
- `docs/implementation-plans/README.md` → 已新增 053 行并更新 pending 区；
- `docs/README.md` → 安全审计入口保留，指向审计目录。

---

## 5. 建议的执行顺序

1. 先做 **P0 盘点**（不写代码），确认 transport、旧路径流量、附件依赖；
2. 按 **P1 → P2 → P3 → P4** 串行，P1/P2 可在同一集成窗口并行；
3. **P4 完成后**再做 **S1（A-01）**；
4. 文档/编号调整在 P0 或 P4 后做，避免边实施边改索引；
5. 每一步都保留旧路径别名与回滚窗口。

---

## 6. 已确认（2026-11-05）

- `REMEDIATION-PLAN.md`、`PATH-MIGRATION-PLAN-20261105.md` 已移到 `docs/implementation-plans/pending/0011`、`0012`；
- `0010` 已移入主目录 `053-ai-adversarial-code-audit-20261104.md`；
- 阶段拆分按 5+1 执行；若后续需要更小步，可把 P1/P2 再拆成“后端新路径”“SDK/前端切换”两个子阶段，但会增加发布次数。
