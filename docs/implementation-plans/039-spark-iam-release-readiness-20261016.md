# SparkIAM 发布就绪清单：部署参数、影响评估与回滚（2026-10-16）

> 适用性更新（2026-10-19）：本文件是参数、影响与发布检查清单，不是当前部署状态报告。原“未提交/未改 Nacos/未执行 SQL”仅描述 2026-10-16 当轮，不作为今天事实。环境状态以 [逐环境验收台账](../deploy/current-environment-acceptance-20261019.md) 为准；本次未执行启动或协议测试。

适用范围：Step 1～Step 10 已完成的本地实现（`spark-iam` + `spark-iam-server`）。本文件回答两个发布前置问题：
**要配哪些参数**、**对现有部署有什么影响**。目标环境验收项单独列在 §6。

> 历史证据：2026-10-16 记录框架两线与宿主本地验证通过。后续存在迁移和实现更新，发布前须重新核对指定制品，不能沿用当轮未执行状态。

## 1. 部署参数清单

### 1.1 框架 `spark-iam`（`spark-iam.authorization-server.*`）

| 键                                           | 默认           | 校验                                     | 开启后的效果                                | 回滚                         |
| ------------------------------------------- | ------------ | -------------------------------------- | ------------------------------------- | -------------------------- |
| `endpoints.par`                             | `/oauth/par` | 空白回落默认；纳入协议端点范围与安全链放行                  | 仅定义路径，端点是否可达取决于宿主是否装配 PAR 存储          | 删除即回默认路径                   |
| `par.request-uri-ttl-seconds`               | `60`         | 非整数由 Binder 拒绝；越界（10～300）启动失败          | 引用在 `/authorize` 的消费窗口                | 调回默认值                      |
| `par.require-pushed-authorization-requests` | `false`      | 本次未运行该值的启动验收；不得沿用“端点尚未消费”的旧解释 | 无（当前不可开启）                             | 保持 `false`                 |
| `jwks-enabled`                              | `true`       | —                                      | JWKS 路由是否注册、Discovery 是否发布 `jwks_uri` | 置回 `true`（JWT 部署必须为 true）  |
| `discovery-enabled`                         | `true`       | —                                      | Discovery 路由是否注册                      | 置回 `true`（OIDC 部署必须为 true） |

### 1.2 宿主 `spark-iam-server`（协议面与 PAR）

| 键                                              | 默认                  | 校验                                                        | 开启后的效果                                                                                       | 回滚                           |
| ---------------------------------------------- | ------------------- | --------------------------------------------------------- | -------------------------------------------------------------------------------------------- | ---------------------------- |
| `spark-iam.authorization-server.par.enabled`   | `false`             | `true` 且无 Redis → **启动失败**（不回落内存）                         | 注册 Redis PAR 存储；PAR 端点、Discovery 字段、`/authorize` 的 `request_uri` 消费同时生效                      | 置 `false`（端点与字段一起消失）         |
| `spark.iam.protocol-plane.issuer`              | 未配置                 | 配置后启用协议面契约校验：必须等于 `spark-iam.authorization-server.issuer` | 同时**激活受众策略**（见下条）                                                                            | 删除该键即关闭校验与受众策略               |
| `spark.iam.protocol-plane.oauth-metadata`      | `true`              | —                                                         | 声明发布 OAuth 元数据                                                                               | 保持默认                         |
| `spark.iam.protocol-plane.oidc-enabled`        | `true`              | `true` 时要求 `discovery-enabled=true`                       | OIDC 能力声明                                                                                    | 按需                           |
| `spark.iam.protocol-plane.access-token-format` | `jwt`               | 仅支持 `jwt`（其它值启动失败）                                        | 一期不引入 opaque token                                                                           | 保持 `jwt`                     |
| `spark.iam.protocol-plane.audience-policy`     | `required-resource` | 取值仅 `required-resource` / `default-client`                | `required-resource`：缺 `resource` 时换令牌返回 `invalid_target`；`default-client`：回退 `aud=client_id` | 显式设 `default-client` 可回到宽松形态 |

> **必须成对配置**：只设 `protocol-plane.issuer` 而不设 `audience-policy` 会启用代码默认值
> `required-resource`，即"缺 `resource` 的客户端开始换不到令牌"。发布前务必显式写出期望值。

### 1.3 宿主 `spark-iam-server`（受信内省）

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `iam.introspection.scope.enabled` | `false` | 关闭即回到框架默认"同 client"；开启且无 Redis 会启动失败 |
| `iam.introspection.scope.trusted-callers` | 空 | 只填**已验证的调用方 client id**（例如内省专用客户端）；名单外回落默认语义 |
| `iam.introspection.scope.client-allow-list` | 空 | 非空时只认该集合（比"同租户"更紧，且优先于受众匹配） |
| `iam.introspection.scope.cross-client-rate-limit` | `60` | 跨客户端自省单窗口上限，超限按 `active=false` |
| `iam.introspection.scope.cross-client-rate-window` | `1m` | 限流窗口 |
| `iam.introspection.scope.caller-audience-match` | `false` | 受信调用方**已绑定**该 token 的 `authorized_resource` 时允许跨租户自省（新增能力，§5 有风险说明） |

### 1.4 BFF 相关

| 键 | 位置 | 默认 | 说明 |
| --- | --- | --- | --- |
| `spark-iam.bff.storage-mode` | 宿主 BFF | `redis` | 生产保持 `redis` |
| `spark-iam.bff.allow-in-memory` | 宿主 BFF | `false` | `storage-mode=memory`（旧值 `in-memory` 需迁移）必须显式豁免才放行，否则启动失败 |
| `spark-iam.bff.registration-id` | 框架 BFF starter | 未配置 | 配置后才装配授权 URL 渲染器（BFF 复用框架客户端时使用） |
| `spark-iam.oauth2.clients.<id>.par-endpoint` | 客户端注册 | 未配置 | 配置后该客户端走 PAR；未配置保持直连授权参数 |
| `spark-iam.oauth2.clients.<id>.require-par` | 客户端注册 | `false` | `true` 且缺 `par-endpoint` 时构造失败（fail-fast） |

### 1.5 数据库脚本（本仓库 `scripts/sql/v1/mysql`）

| 步骤 | 文件 | 类别 | 说明 |
| --- | --- | --- | --- |
| 0008 | `0008-application-protocol-profile-mysql.sql` | REQUIRED | 建 profile、资源目录、应用绑定三表（含注释） |
| 0009 | `0009-application-protocol-profile-seed-mysql.sql` | REQUIRED | 存量有效应用补 `apollo-projected`；不覆盖显式登记 |
| 0010 | `0010-introspection-client-verify-mysql.sql` | MANUAL | **只读**核对内省专用客户端登记结果，不写库、不回显密钥 hash |

## 2. 对现有部署的影响

### 2.1 默认零影响（无需任何动作）

- 框架所有新增能力默认关闭或仅在宿主装配后生效：没有 `PushedAuthorizationRequestStore` 就没有 PAR 端点、
  没有 Discovery 字段、`/authorize` 也不接受 `request_uri`（带 `request_uri` 会明确 `invalid_request`，
  不会静默当普通授权处理）。
- 内省策略默认关闭；`trusted-callers` 为空时即使打开开关也不放行任何跨客户端自省。
- 受众策略在 `protocol-plane.issuer` 未配置时不注册，保持历史行为（带 `resource` 才写 `aud`）。
- BFF 默认 `storage-mode=redis`，未配置 `allow-in-memory` 时不会退化。

### 2.2 按动作出现的行为变化（逐条核对）

| 执行动作 | 出现的变化 | 需要提前确认 |
| --- | --- | --- |
| 执行 0008/0009 | 新增三张表与存量应用 profile；不改既有表结构 | 迁移窗口；脚本为幂等结构检查 |
| 登记应用资源绑定 | 该应用的授权请求**才**允许携带 `resource`（此前任何 `resource` 都会被 `invalid_target` 拒绝） | 哪些应用需要资源、绑定的受众值 |
| `par.enabled=true` | PAR 端点与 Discovery 字段出现；PAR 请求的浏览器 URL 只能带 `client_id` + `request_uri` | BFF/三方是否已按 PAR 改造；回滚顺序 |
| `protocol-plane.issuer` 配置 | 启动校验生效（issuer 必须一致）+ 受众策略生效（默认 `required-resource`） | 所有需签发 token 的客户端是否都会带 `resource`；否则显式设 `default-client` |
| `iam.introspection.scope.enabled=true` + 白名单 | 名单内调用方获得跨客户端自省能力（默认同租户），并额外收到 `tenant_id` / `aud` | 白名单内容、限流阈值、审计看板是否需要新增分类 |
| `caller-audience-match=true` | 受信调用方绑定该资源时可跨租户自省 | 调用方是否为受信资源服务器；绑定是否由运营登记 |
| BFF 配置 `par-endpoint` | 登录跳转地址只剩 `client_id` + `request_uri`（浏览器可见变化），回调不变 | BFF 能否正确保存/消费事务；旧 `recovery_token` 链路是否已按 PAR 重启 |

### 2.3 破坏性 / 兼容性清单

1. **框架 BFF core `BffLoginCoordinator` 构造器变更**：改为必须传入 `BffAuthorizationUrlRenderer`
   （URL 拼接已从 core 移出）。使用框架 BFF starter 的宿主需要注入渲染器；本仓 `user-web-bff`
   不依赖该构造器，不受影响。
2. **`resource` 语义收紧**：绑定集合外或缺失 `resource`（在 `required-resource` 下）都会 `invalid_target`，
   错误发生在令牌签发（`/oauth/token`）。
3. **平台资源共享目录写入限制**：`PLATFORM` 行只能由 `master` 租户管理员维护，其它租户需在管理界面上隐藏相关操作。
4. **资源停用预检**：仍有启用绑定时禁止停用，错误会回报受影响绑定数量（不给应用清单，避免跨租户泄露）。
5. **内省审计分类新增**：`CALLER_AUDIENCE_MATCH`、`AUDIENCE_MISMATCH`；按枚举白名单统计的看板需要同步。

## 3. 推荐发布顺序与回滚

发布顺序（每一步都可独立停下）：

1. 框架侧单测/两线 reactor → 本地 install（顺序不可颠倒，宿主依赖新 SNAPSHOT）；
2. 宿主 reactor → 执行 0008/0009（维护窗口）→ 用 0010 核对登记前置；
3. 登记各应用的资源绑定（先绑定、后开策略）；
4. 宿主配置：`protocol-plane.*`（显式写 `audience-policy`）→ `par.enabled=true` → 内省开关与白名单；
5. BFF 切 PAR（先 `user-web-bff`，再评估其它 BFF）；
6. 目标环境验收（§6），最后才按已确认客户端范围评估强制 PAR，不能把全局开关与客户端策略混为一谈。

回滚（方向始终更严）：

- PAR：先回滚 BFF 侧（停用 `par-endpoint`），再关 `spark-iam.authorization-server.par.enabled`；
  已经签发的 `request_uri` 会随 TTL 失效，回滚期间不要继续把用户往旧引用上跳。
- 受众策略：把 `audience-policy` 显式改为 `default-client`（比删除 `protocol-plane.issuer` 更可控，
  因为删除会同时关掉启动校验）。
- 内省：先移除白名单条目（等价回到现状），必要时再关 `iam.introspection.scope.enabled`。
- 数据库：0008/0009 只新增表与 profile 行，回滚只需停用新能力；**不删除**共享资源目录与绑定。

## 4. 协议面错误矩阵（汇总）

| 场景 | 端点 | 对外表现 |
| --- | --- | --- |
| 客户端认证失败 | `/oauth/par`、`/oauth/introspect` | `invalid_client`（401），Basic 场景附 `WWW-Authenticate` |
| 混用客户端认证方式（Basic + 表单凭据） | `/oauth/par` | `invalid_request`（400） |
| `response_type` 缺失/不受支持、回调未登记、PKCE 缺失或方法非 S256 | `/oauth/par` | `invalid_request` / `unsupported_response_type`（400），统一不回显入参 |
| scope 超出登记、`resource` 为空 | `/oauth/par` | `invalid_scope` / `invalid_target`（400） |
| 存储不可用 | `/oauth/par` | `server_error`（500），不泄漏内部码 |
| 带 `request_uri` 的请求携带其它参数、重复引用、未知/过期/重放/跨 client/tenant、PAR 未装配 | `/oauth/authorize` | 统一 `invalid_request`（400），不创建 interaction、错误 caller 不销毁合法引用 |
| 存储不可用 | `/oauth/authorize` | 500 + 通用描述（收敛错误码 + `iam_error_code=server_error`） |
| `resource` 不在客户端绑定集合 / 值为空 | `/oauth/authorize`、`/oauth/token` | `invalid_target`（400） |
| `required-resource` 下缺 `resource` | `/oauth/token` | `invalid_target`（400）；不签发无受众 JWT |
| refresh 请求了不同 `resource` | `/oauth/token` | `invalid_target`（沿用原有"不得改变受众"校验） |
| 范围外/未知/过期/撤销/无权自省 | `/oauth/introspect` | 一律 `200 + active:false`，逐字节不可区分 |
| 内省调用方认证失败 | `/oauth/introspect` | 401，不透露令牌存在性 |

## 5. 风险与注意事项

1. `audience-policy` 与绑定登记必须"先绑定、后开策略"，否则相关应用会立刻换不到令牌。
2. `caller-audience-match` 是**放宽**动作：开启前确认调用方是受信资源服务器且绑定由运营登记。
3. 只读目录接口复用运行期查询、无缓存；不要为了前端性能单独加缓存，除非与写入失效策略一起设计。
4. 停用资源前必须解除绑定；错误只回报数量，不给应用清单。
5. 内省响应中的 `tenant_id` / `aud` 只对受信调用方披露；普通客户端自省自有令牌的响应形态与历史一致。

## 6. 目标环境待验收（未完成，不在本地造假）

| 项 | 说明 |
| --- | --- |
| SP4-3 | `kid` overlap 轮换验收；统一域名透明代理下 issuer / JWK Set 不被改写 |
| SP4-6 | 协议面负向矩阵在 dev/test 的真实联调（含关闭、缺失、不匹配路径） |
| PAR 存储 | 真实 Cluster / Sentinel 故障切换与多实例切换 |
| 内省联调 | `apollo-iam-server` 侧专用 client 登记 + 受信调用方真实链路 |
| 内省专用客户端 | 管理面签发凭据并执行 0010 核对（本仓只交付只读校验脚本） |

### 2026-10-17 Step 12 本地启动补充

- dev 原始 Nacos 属性优先于命令行：正式切换须在配置源落实 `oss.register: none` 并删除 configs，
  不能仅凭命令行声明完成切换。旧框架 JAR 必须先升级。
- 本地 dev 需要显式 `apollo.oss.runtime.environment=dev`；环境编码必须与有效发布快照一致。
- 本地隔离副本已确认拒绝 provider 与无 configs 可启动，但 health 为 503：缺少 OSS 首次发布快照。
  **暂不满足 OSS 运行发布门禁**；需合法快照、原始构件 health UP、桶检查与附件链证据。
- 本轮关闭发布、桶检查、密钥物料初始化与服务注册；这些覆盖项不代表目标环境最终开关。
- 临时去除 bootstrap marker 的启动副本仅作配置隔离实验，不得用于正式发布。
- 未 deploy、未执行数据库迁移、未显式修改远程 Nacos。完整证据见 Step 12 记录 §9。

### 2026-10-17 dev Nacos 配置迁移已执行

用户授权后，dev `spark-iam-server.yaml` 已切换 `oss.register=none`、删除 configs，
新增 `apollo.oss.runtime.environment=dev`。原始构件本地启动成功，实际装配拒绝 provider；
属性来源确认为 dev Nacos，已不依赖临时去 marker 副本。
配置已备份并回读核验，详见 Step 12 §10。
**health 仍为 503：缺少有效 OSS 首次发布快照，完整运行发布门禁尚未满足。**
未 deploy 到远程仓库，未执行数据库迁移。旧版框架实例在此配置下重启会绑定失败，
目标实例必须先具备包含 NONE 的框架 JAR；本轮仅验证本机原始构件。
