# Step 11：WS9 文档与图示交付（2026-10-16）

范围：总体方案 §3 WS9（SP9-1～SP9-6）与 §11 未决项 25（发布前部署参数清单 + 对现有部署的影响评估）。
本轮不改动运行时代码，只交付文档、图示与索引，把 Step 1～Step 10 已落地的能力补齐
“使用步骤 / 机制图 / 示例 / 错误矩阵 / 回滚说明”。

## 1. 已完成

### 1.1 发布就绪清单（§11 未决项 25，用户明确要求）

`spark-iam-release-readiness-20261016.md`：框架与宿主两侧新增/变更配置键（含默认值、启动校验、回滚方式）、
默认零影响说明、逐动作影响评估、破坏性/兼容性清单、推荐发布顺序与回滚、协议面错误矩阵汇总、风险与目标环境待验收项。

本轮对其做的唯一补充是**把“profile 没有写接口”“启动期全量绑定校验未全部落地”两条缺口写进各指南的未完成项**，
避免发布方误以为 profile 可以通过管理 API 修改。

### 1.2 配置与使用指南（`docs/guides/`，新增目录）

| 文件 | 计划项 | 覆盖内容 |
| --- | --- | --- |
| `guides/README.md` | WS9 索引 | 使用顺序、能力清单、SP9-1～SP9-6 门禁状态表（含未完成项） |
| `guides/application-profile-and-resource-catalog.md` | SP9-1 | 三张表字段语义、管理 API 契约（7 条路由）、登记/绑定/读回/开策略步骤、示例 JSON、错误矩阵、profile 无写接口等缺口、回滚、验证命令 |
| `guides/par-and-bff-login-runbook.md` | SP9-2 | 前置条件、框架/宿主/客户端三级配置、开启五步、PAR 请求响应与恢复链、错误矩阵与排障、回滚顺序、两线 + 宿主验证命令、多实例待验收 |
| `guides/trusted-introspection.md` | SP9-3 | 专用客户端登记字段表、`0010` 只读核对、配置与开启/回滚顺序、七层判定顺序、消费方字段契约、错误矩阵、审计枚举、验证命令 |
| `guides/protocol-plane-and-audience.md` | SP9-4 | 四层事实来源、配置样例、四条启动校验规则、受众策略生效点与出口、Discovery/JWKS 契约与 golden 向量、错误矩阵、回滚、验证命令 |
| `guides/error-matrix-and-troubleshooting.md` | SP9-6 | 三步定位法、宿主与框架协议面错误矩阵（含日志线索）、框架客户端失败路径、审计/操作日志线索、禁止绕过手段、验证命令 |

SP9-5（`oss.register: none`）依赖 Step 12，本轮**未创建**文档，在索引中显式标为“未开始（依赖 Step 12）”，
不满足门禁第 1 条的能力不标记完成。

### 1.3 机制图（`anthropic-diagram` 技能，可编辑 `.drawio` + SVG/PNG 预览）

| 图 | 对应 | 内容 |
| --- | --- | --- |
| `par-request-uri-flow.drawio` | SP9-2 | 阶段一 PAR 签发（同槽原子提交、恢复预算消费且不返还）→ 阶段二 `/authorize` 只消费引用、只允许 `client_id` + `request_uri`；错误出口 `400 invalid_request` 与存储故障 `500`（不回落） |
| `application-profile-resource-audience.drawio` | SP9-1 | 登记数据（profile/资源目录/绑定）→ 运行期事实解析（快照、authorize 校验、签发期受众）→ 令牌受众出口；`invalid_target`、停用被拒（仅回报数量）两个失败出口 |
| `trusted-introspection-decision.drawio` | SP9-3 | ① 认证 → ② trusted-callers → ③ 跨客户端判定链（限流 → allow-list → 同租户 → 受众匹配）→ ④ 命中判定；四个出口：401、回落同 client、允许（附 `tenant_id`/`aud`/`sub`）、拒绝（不可区分） |
| `protocol-plane-configuration-sources.drawio` | SP9-4 | 部署级声明（Nacos）→ 框架端点开关 → 启动校验（不一致即拒绝启动）→ Discovery/JWKS 与 `aud` 策略出口；底部注明应用级事实与密钥位置 |

四张图都在 `docs/diagrams/`（唯一图表目录），并登记到 `docs/diagrams/README.md`。

### 1.4 索引与状态回写

- `docs/README.md` 新增“配置与使用指南”分类入口；
- 总体方案 §3 WS9 增加交付状态段（SP9-5 未完成、图已过校验）；
- 总体方案 §11 未决项 25 状态从“待产出”改为“已产出”并指向发布就绪清单。

## 2. 未完成

1. **SP9-5**：`oss.register: none` 的部署步骤与回滚说明依赖 Step 12（框架侧未实现、未获发布授权）。
2. **管理面 profile 写接口**：本轮只交付资源目录与绑定的写 API；`protocol_profile` 变更仍无 HTTP 接口，
   已写入指南的未完成项，需要时由 SP0-4 补接口与其校验。
3. **启动期全量绑定校验**：当前只有运行期 fail-closed 解析，没有启动期全库扫描校验。
4. **目标环境验收**：SP4-3（`kid` overlap/透明代理）、SP4-6（协议面负向矩阵）、PAR 的 Cluster/Sentinel 与多实例、
   内省专用客户端的真实跨仓库联调都未执行，均已在文档中标注为待验收。
5. 未 commit 之外的任何动作未做：未发布制品、未改 Nacos、未执行数据库迁移、未做目标环境联调。

## 3. 风险

1. 文档与实际代码漂移是这类交付的主要风险：本轮的配置键、路由、字段与枚举都从代码与既有专项记录中复读，
   指南里也写明“以代码为准”，但后续任何配置变更仍需同步 `docs/guides/` 与发布就绪清单。
2. `audience-policy` 默认值 `required-resource` 一旦随 `protocol-plane.issuer` 一起生效，会让未绑定 `resource`
   的客户端立刻换不到令牌；文档在指南与发布清单里都要求“先绑定、后开策略”，并列了回退动作。
3. 内省 `caller-audience-match` 是放宽项：文档要求开启前确认调用方是受信资源服务器且绑定由运营登记。
4. 图与文档只描述已实现语义；SP4-3/SP4-6 与多实例未验收前，不能据此声明生产可用。

## 4. 下一步

1. 评审本轮指南与四张图（可直接看 `docs/guides/README.md` 的状态表与 `docs/diagrams/*.png`）。
2. Step 12（`oss.register: none`）：先确认 sparkzxl-framework 访问与发布授权，再按 SP8-1～SP8-4 执行；
   完成后补 SP9-5 的部署步骤、启动顺序图与回滚说明。
3. 目标环境验收排期：SP4-3、SP4-6、PAR 多实例/Cluster、内省跨仓库联调。

## 5. 实际检查结果

- 图表几何校验（`anthropic-diagram` 校验器）：四张图均为 `OK ... (0 warning(s))`；
  过程中修掉两类缺陷：draw.io 纯文本标签里 `&lt;br&gt;` 被当字面量渲染（改为 `&#10;` 换行）、
  标题带与节点重叠（列标题与 ① 节点重叠 20px，下移退出）。
- PNG 目检四项（压字 / 覆盖容器标题 / 连线穿字 / 边标签压标题带）逐张通过；连接线之间无交叉：
  跨行连线（`/authorize` 消费链、内省未命中出口、协议面右列出口）全部使用显式 `mxPoint` 走廊，
  未依赖 draw.io 自动路由。已将“连接线之间不得交叉、必须绕开节点与容器标题”记入本记录。
- 文档事实核对：配置键与启动校验读自 `ApolloProtocolPlaneProperties/ContractValidator`、
  `ApolloIntrospectionScopeProperties`、`PushedAuthorizationRequestStoreConfiguration`、
  `BffStorageModeContractValidator`；管理 API 路由与 DTO 字段读自 `ApplicationResourceCatalogController`
  与对应 DTO；内省扩展字段读自 `ApolloIntrospectionFieldContributor`；判定顺序读自 `ApolloTenantIntrospectionScopePolicy`。
- 本轮未改运行时代码，因此未重跑三线 reactor；最近一次三线全绿证据为 Step 10 的
  `spark-step10c-boot2.log`（1957）、`spark-step10c-boot3.log`（2042）、`spark-step10c-host.log`（1849，7 skipped）。

## 6. 变更文件清单

新增：

- `docs/guides/README.md`
- `docs/guides/application-profile-and-resource-catalog.md`
- `docs/guides/par-and-bff-login-runbook.md`
- `docs/guides/trusted-introspection.md`
- `docs/guides/protocol-plane-and-audience.md`
- `docs/guides/error-matrix-and-troubleshooting.md`
- `docs/diagrams/par-request-uri-flow.drawio` / `.png` / `.svg`
- `docs/diagrams/application-profile-resource-audience.drawio` / `.png` / `.svg`
- `docs/diagrams/trusted-introspection-decision.drawio` / `.png` / `.svg`
- `docs/diagrams/protocol-plane-configuration-sources.drawio` / `.png` / `.svg`
- `docs/implementation-plans/spark-iam-release-readiness-20261016.md`
- `docs/implementation-plans/spark-iam-step11-ws9-docs-and-diagrams-20261016.md`（本文件）

修改：

- `docs/README.md`（新增指南分类入口）
- `docs/diagrams/README.md`（登记四张新图）
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`（WS9 交付状态、未决项 25 状态）

## 7. 验证命令与结果

```sh
cd spark-iam-server/docs/diagrams
for f in par-request-uri-flow application-profile-resource-audience trusted-introspection-decision protocol-plane-configuration-sources; do
  python3 /Users/zhouxinlei/.codex/skills/anthropic-diagram/scripts/validate_drawio.py "$f.drawio"
done
# 结果：四张图全部 OK（0 warning）

bash /Users/zhouxinlei/.codex/skills/anthropic-diagram/scripts/export-diagram.sh <name>.drawio
# 结果：每张图产出同名 PNG（2x）与 SVG，并逐张目检
```

## 8. 未决事项及影响

1. **profile 写接口缺失**：管理界面目前无法把应用改成 `standard-jwt-oidc`；需要时按 SP0-4 补接口，
   在此之前变更 profile 必须走受控运维流程并保留回滚。
2. **启动期全量绑定校验缺失**：非法登记只能在运行期被 fail-closed 挡下（表现为该应用拿不到资源），
   不会在启动时暴露。
3. **SP9-5 待 Step 12**：`oss.register: none` 未实现，其部署步骤/启动顺序图/回滚说明不可提前编写，
   否则会写出与框架实际行为不一致的文档。
4. **部署参数清单属于“本地已核对”而非“已在环境验证”**：清单里的启动失败路径来自单元测试与代码契约，
   仍按计划在目标环境复核（SP4-6）。
