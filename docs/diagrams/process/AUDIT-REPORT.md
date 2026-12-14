# 图表与现有实现出入审计报告

> 审计范围：`spark/spark-iam-server/docs/diagrams/process/` 全部 52 个 archify HTML（对应 50 个源 drawio）。
> 事实基准：当前工作区代码（以代码为准，设计文档仅作对照）。工作树含未提交的 OSS 分片上传改动，已区分。
> 全部证据（逐条断言表）在 `.archify/audit/` 下 8 份分组报告：audit-f1 / audit-h2 / audit-e / audit-g / audit-a / audit-b / audit-c2 / audit-df2。

## 总体结论

- **完全一致**：2 张 —— oss-register-none-startup-order、application-profile-resource-audience。
- **高度一致（仅措辞/列名简称级差异）**：3 张 —— par-request-uri-flow、social-login-data-model（表结构逐列一致）、user-plaintext-reveal-flow-20261027。
- **有出入**：33 张 —— 核心机制成立，但类名/表名/端点/分支顺序与现状不符（多为图沿用早期设计稿，代码已演进）。
- **大部分未实现**：3 张 —— user-security-lifecycle-dimensions（pending/0004 评审稿）、identity-provider-platform（008 早期稿）、供应商配置到登录闭环（008 目标态）。
- **部分未实现**：2 张 —— otel 两页（部署期/导出期仅草案）、oss-storage-audit-archive（归档/历史查询未启动）。

## 高频出入模式（按主题）

1. **子域/目录收敛未同步**（4 图）：ddd-and-module-boundaries、iam-persistence-boundaries、self-service-registration-flow、identity-provider-platform 使用旧子域名（Identity/Organization/Access、protocol/interaction/federation、apollo-user-center），实际已收敛为 administration:{principal,oauth,authentication,platform,shared} + iam:{authorization,telemetry,shared}（DomainPackageShapeArchitectureTest 锁定）。
2. **运行期表迁移**（5 图）：mfa 策略 sys_application_mfa → sys_application_verification_policy；scope 触发 sys_oauth_scope.min_acr 已删除（D-8）；sys_application_endpoint 已删除（0038）；sys_application_login_policy → tenant_login_policy；sys_auth_server_event → sys_iam_event 系。
3. **早期设计稿类名**（8 图）：PublicRegistrationService/RegistrationContext/PublicUserRegistrationPort、IdentityOutcomeResolver/Social Provider Coordinator/Provider Registry、SocialCallbackRouter、TrustedFunctionEnum、EventPublisher、PasskeyAuthenticationMethod 等在代码中均不存在。
4. **「必须」语义已放松或反转**（6 图）：trusted-introspection 的「同租户」判定已删除；社交 state 消费是 Lua GET+DEL（非 GETDEL，框架侧甚至保留键）；重置撤销是异步轮询且开关默认关闭；密码分支不再强制挑战；TokenEndpointRenderer 未删除；错误码收敛未走 Descriptor 唯一事实源。
5. **能力比图多**（6 图）：051 已加 knowledge 步/热开关/WebAuthn/Passkey；恢复链路已支持 PAR；MFA 步进已支持 Passkey 与 DISABLED 短路；BFF 退出已接 RP-Initiated Logout（会结束 SSO，图说不会）。
6. **仅设计稿**（5 图/组）：user-security-lifecycle 全套（pending/0004）；IdP 平台 Definition/Schema/多协议适配器/Vault·KMS/iconKey/AUTO_REDIRECT/Health Check（008/010 P1-P4）；ALTCHA 审计与 CODE_SENT；注册流程 DISPATCHING/LOCKED/CANCELLED；OTel 部署期 init-container 与导出期 Collector。

## 需要你裁决的事项

1. **图与代码不一致时以谁为准**：这批 drawio 是历史事实快照；本次重画忠实保留了原内容。若要「图反映现状」，需修订源 drawio 或在图上标注「设计稿 N，未实现/已改」。
2. **两处治理落差（非图表问题）**：extension_password 无独立关闭开关且新建 SERVER 应用默认授予（与 AGENTS.md「存量 Password Grant 仅作隔离兼容」冲突）；宿主 AuthorizationInteractionExceptionAdvice 未补「禁止二次渲染」守卫（048 §113）。
3. **前端 failed 弹窗不可达**：MfaVerifyModal 的 failed 态在 useMfaAction 中赋值后立即关闭，疑似 bug（051-interaction 图 §审计）。

## 分组报告索引

| 组 | 覆盖图 | 文件 |
| --- | --- | --- |
| audit-a | MFA/passkey/051×2/password-ca（5） | 子智能体回报（对话存档） |
| audit-b | IdP 平台×2/供应商闭环/社交 ERD/ALTCHA（5） | 同上 |
| audit-e | 租户边界/恢复时序/上下文绑定/InvocationContext/失败契约/Flow 生命周期（6） | 同上 |
| audit-g | DDD 边界/持久化边界/错误处理对比/多方言对比/用户安全生命周期/详情页布局（6） | 同上 |
| audit-f1 | 注册与重置安全 6 图 | .archify/audit/audit-f1.md |
| audit-h2 | 多前端部署/交互路由/OTel×2/OSS 归档/OSS 启动顺序（6） | .archify/audit/audit-h2.md |
| audit-c2 | Claim Mapper SPI/注册客户端扩展/图1/受众贯通/协议面配置（5） | .archify/audit/audit-c2.md |
| audit-df2 | BFF×2/明文揭示/数据保护×3（6） | .archify/audit/audit-df2.md |
| lead 直核 | PAR/受信内省/050/密钥轮换×2/RP-Logout（audit-d 中断后由 lead 补核） | 本报告 + 对话汇总 |

> 注：52 张图全部覆盖；audit-d 原始组中断，其 8 张由 lead 直核 6 张 + df2 组补核 2 张完成。

---

## 裁决与执行记录（2026-12-13，用户确认）

1. **权威源切换**：docs/diagrams/process/ 的 archify HTML 为图表权威；docs/diagrams/ 顶层 .drawio 及旧 .png/.svg 全部废弃删除（git 可找回）；静态产物仅 SVG（archify 导出，auto 双主题），同目录同名。
2. **修正口径**：现状+规划双色——已实现常规绘制，设计稿未落地内容虚线/「规划」标注保留；整图规划稿加 subtitle 前缀「【规划稿 · 大部分未实现】」+ 实现状态卡。
3. **批次**：第一批 8 张（passkey / oauth-host-failure / 051×2 / trusted-introspection / mfa-strategy / bff×2），其余出入图第二批；5 张一致图不动。
4. **合并/退役**：identity-provider-platform 废弃（早期稿）；data-protection-extensibility 并入 data-protection-service；BFF 两张去重；050 与 trusted、图1 与 scope/registered-client 用文字指引互链（archify drilldown 仅限同目录，跨目录不可用）；OSS 三张迁入新结构、dual 保留 direct/relay 退役；删除旧 docs/process/。
5. **孤儿清理**：mfa-strategy-preview.png（零引用）删除；social-login-direct-flow.svg 退役（直连链路已被 010 统一回调取代），引用改指供应商闭环新版。
6. **引用迁移**：docs 内 30 文件 90 处 diagrams 引用批量改指 process/ 新路径 SVG，完成后跑断链校验。
7. **治理文本**：顶层 AGENTS.md 与 spark-iam-server AGENTS.md 的图表约束、diagrams/README.md 治理段同步改写为「process 权威 + SVG 导出 + drawio 废弃」。
8. **代码三问题**（F-1 extension_password 治理缺口 / F-2 宿主退出 Advice 守卫 / F-3 MfaVerifyModal failed 弹窗不可达）：只登记 pending/0008-diagram-audit-code-findings-20261213.md，另开任务修。

执行状态：第一批与第二批修正已派发 draw-a…draw-h 八组并行；draw-i（multi-frontend×2/oss-archive/reg-01/multi-dialect/error-handling）与 J 组（otel×2/050/user-security-lifecycle/frontend-detail/scope-three-tier）因并行上限排队，随后派发。导出/删除/迁移/治理改写待修正完成后由 lead 统一执行。


## 执行状态（2026-12-13 收尾）

- **修正**：43 张按审计修正完成（第一批 8 + 第二批 35），全部 archify finalize 四门禁（validate / deliver / check / browser-check）通过；多数另做 visual-check 截图复核。
- **合并/退役**：identity-provider-platform、data-protection-extensibility（并入 service）、oss-upload direct/relay（并入 dual）、social-login-direct-flow.svg、mfa-strategy-preview.png 已删除；旧 docs/process/ 目录已删除，dual 迁入 process/workflow/。
- **导出**：51 张存活 HTML 全量导出同名 SVG（auto 双主题），0 失败。
- **删除**：diagrams 顶层 118 个 .drawio/.png/.svg 删除，目录仅剩 README.md + process/。
- **引用迁移**：docs 内 92 处链接迁移至新 SVG 路径（28+3 个文件），断链校验 0 broken；0007 计划/验证文档中未创建的 transfer-strategy 图引用改指 dual 图。
- **治理**：顶层与 spark-iam-server 两份 AGENTS.md「图表约束」改写（archify 权威 + SVG 导出 + drawio 废弃 + 现状/规划口径）；diagrams/README.md 与 process/README.md 重写（含状态列与本摘要）。
- **代码问题**：F-1/F-2/F-3 登记于 pending/0008，未动代码。
- **遗留 advisory**（门禁通过，未消除）：oauth-context-binding 1 处交叉、身份供应商目标架构若干交叉、user-security-lifecycle 1 处交叉、050 一处绕行——均为多线汇入同一节点的自动布局结果，未为消除交叉删改关系。


## 扁平化补充（2026-12-13，用户裁决）

- process/ 取消 archify 类型分层，改为扁平结构 `process/<源文件名>/<名称>.html|.svg`（一源一目录；client-secret-rotation-flow 与 otel-standard-access-flow 两源的双页自然合并到同一目录）。
- 六张图的跨图指引文字同步去掉类型段并重出（finalize 全过、SVG 重导出）。
- 新增两张用户补画的 0007 配图（本会话外产出，随扁平化并入索引）：oss-upload-transfer-strategy-20261213、oss-upload-transfer-sequence-20261213。
- 文档链接二次迁移（去类型段）92 处，断链校验 0 broken。

## 功能域归组与英文重命名（2026-12-13，用户裁决）

- process/ 二次调整：取消按 archify 类型的扁平结构，改为**按功能域归类**——oauth(12) / bff(4) / authn-mfa(4) / registration(7) / identity-provider(3) / application-management(5) / data-protection(3) / tenant(2) / oss(5) / platform(6)，共 51 个目录全部改英文名并去掉日期后缀。
- 图内跨图指引随之更新：14 张含跨图相对路径的图重出（finalize 全过、SVG 重导出）；其中 authorization-bff-flow 对 oidc-rp-initiated-logout 的引用为跨组引用，已补 ../oauth/ 前缀。其余交叉引用均为组内相对路径，不受影响。
- 文档链接第三次迁移（补功能域段）92 处，断链校验 0 broken。
- 功能域口径与目录名清单以 process/README.md 为准。
