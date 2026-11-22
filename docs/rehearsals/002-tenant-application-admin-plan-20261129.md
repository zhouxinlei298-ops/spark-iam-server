# 002 · 租户管理 + 应用管理 + 字典管理演练计划

## 1. 基本信息

| 项目 | 内容 |
| --- | --- |
| 编号 | 002 |
| 名称 | 租户管理向导、租户初始化模板、应用管理、字典管理三域闭环演练 |
| 环境 | local |
| 状态 | In Progress |
| 计划日期 | 2026-11-22（编号窗口按 002 演练批次登记） |
| 前序演练 | [001 日常管理 + 扩展属性模板](001-daily-management-extended-attributes-plan-20261122.md)（Passed With Issues） |
| 后端仓库 | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/spark-iam-server` |
| 前端仓库 | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/spark-user-web` |
| 组件库（源码联调） | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/sparkzxl-component-library` |
| 框架（联动修复） | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/sparkzxl-framework` |
| 数据库 | `apollo_local_iam` |
| 服务入口 | `http://localhost:3000` |

本轮承接 001：001 已完成「日常管理」12 菜单与五类主体扩展属性闭环，并在第二、三轮完成租户初始化模板数据化（方案 B，`tenant_bootstrap_template` 平台级模板）与新建租户向导 UI 打磨。本轮验证「租户管理 + 应用管理 + 字典管理」三域闭环，并对 001 修复项做定向回归。演练使用授权测试账号 `admin` 登录；密码由执行人本地提供，不得写入仓库文档、命令记录或证据。

## 2. 目标

1. 验证「租户管理」新建租户向导全流程（基础资料 / 管理员 / 应用 / OSS / 预览 / 创建）与租户切换、租户删除级联。
2. 验证「租户初始化模板」平台级模板的查询、保存（version 递增、契约校验拒绝）、停用回落 classpath、模板变更对新租户生效。
3. 验证「应用管理」应用 CRUD、应用类型字典对齐、OAuth client / secret / scopes 配置联动、发版与回滚提示。
4. 验证「字典管理」对 `applicationType` 等数据类型的维护能即时生效到租户向导与应用模块。
5. 对 001 修复项做定向回归（五主体扩展属性冒烟、用户组编码唯一、企业信用代码长度、角色/岗位类别 fail-closed、日志口令打码）。
6. 完成后端接口健壮性矩阵与关键链路分析；P0/P1 问题当轮修复并回归。

## 3. 范围

### In Scope

#### 功能页面

- 租户配置 / 租户管理：新建租户向导（五步）、租户切换、租户编辑、租户删除。
- 平台管理 / 租户初始化模板：模板查询、JSON 编辑保存、启停开关。
- 租户配置 / 应用管理：应用列表、新建应用、应用编辑、应用删除、应用详情（OAuth client / secret / scopes 配置）、OAuth scope 管理。
- 平台管理 / 字典管理：字典分页、字典项维护（批量保存）、字典分类、按数据类型查询。
- 001 回归面：组织列表 / 用户列表 / 用户组管理 / 角色管理 / 岗位管理 / 菜单管理 / 企业列表 / 扩展属性配置（冒烟级）。

#### 数据表

- `tenant_info`、`tenant_bootstrap_template`、`sys_application`、`sys_application_client`、`sys_application_client_secret`、`sys_application_client_scope`、`sys_dict`、`sys_dict_category`
- 租户引导产物表（分组 / 角色 / 模板 / 模板字段 / 用户 / 组织 / 岗位 / 菜单等，随租户删除级联核对）

### Out of Scope

1. 不操作 dev 环境，不做发布、部署或生产验收。
2. 不执行 Git commit、push。
3. 不验证真实 OAuth 授权码登录闭环之外的第三方登录、邮件、短信能力。
4. 缓存治理、索引迁移、批量查询重构等性能专项只分析登记，不实施。
5. 001 已登记的遗留债务（L-1/L-2/L-3/L-6 ~ L-10/L-14/L-16/L-17）不重复整改，只做状态核对。

## 4. 前置条件

1. 本地 Nacos 可访问（namespace `998b79c4-…`）。
2. 本地 MySQL `apollo_local_iam` 可访问，`tenant_bootstrap_template` 表存在且含 `standard` 激活模板（0013 迁移已执行）。
3. `spark-iam-server` 以 local profile、Zulu-8 启动，监听 `8701`，注入密钥物料目录（团队文档约定 `APOLLO_SECURITY_KEY_DIR=$PWD/security`）。
4. `spark-user-web` 以 `pnpm dev:link`（`VITE_LINK_COMPONENTS=../sparkzxl-component-library`）启动，监听 `3000`，`/api` 代理到 `http://localhost:8701`。
5. admin 账号具备 master 工作租户与 `platform:admin` 权限。
6. 演练数据使用 `rehearsal_` 前缀（租户 `rehearsalt*` 沿用 001 命名），保证可识别、可清理。

## 5. 启动与访问

| 服务 | 地址 / 端口 | 说明 |
| --- | --- | --- |
| 前端 | `http://localhost:3000` | 真机浏览器访问，dev:link 源码联调模式 |
| 后端 | `http://localhost:8701` | local profile，授权服务器 + BFF + 管理 API |
| Nacos | `http://127.0.0.1:8848` | 本地配置中心 |
| MySQL | `127.0.0.1:3306` / `apollo_local_iam` | 本地数据库 |

前端业务 API 统一经 BFF 会话访问；页面不保存 OAuth Access Token，不手工传租户 ID。

## 6. 基线检查

### 6.1 仓库基线

1. 分别记录 `spark-iam-server`、`spark-user-web`、`sparkzxl-component-library`、`sparkzxl-framework` 的分支、HEAD、dirty 文件数（001 修复与二/三轮改动均在工作区未提交，属本轮验证对象）。
2. 保留既有本地改动，不 stash、不 revert。

### 6.2 服务基线

1. 后端 `/actuator/health` 200；`/admin/tenant/bootstrap-template`、`/admin/dict/*`、`/admin/application/*`、`/admin/tenant/bootstrap*` 端点已注册。
2. 前端 dev server 200；`@sparkzxl/ui-components` 解析到组件库源码（dev:link 生效）。
3. 真机浏览器 `admin` 登录成功，BFF 会话与工作租户正常。

### 6.3 数据库基线

1. `tenant_bootstrap_template`：`standard` 模板行存在、status=启用、记录当前 version。
2. `tenant_info`：记录既有租户（master / platform-iam），确认无 `rehearsal` 残留租户。
3. `sys_dict`：`applicationType` 既有行（server/pc/app/wap）；`sys_dict_category` 分类完整。
4. `sys_application`：记录既有应用与 `is_delete=1` 演练残留（drill-* 系列，演练前遗留）。

## 7. 演练矩阵

### 7.1 租户管理（新建租户向导全流程 + 切换 + 删除级联）

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| T-1 | 基础资料步骤校验拦截 | 必填缺失 / 非法租户标识被拦截，错误文案干净 |
| T-2 | 管理员步骤校验拦截 | 必填缺失 / 密码强度不足被拦截（前后端同口径） |
| T-3 | 应用步骤：新增应用 | 新增行合法保存；类型下拉来自 applicationType 字典 |
| T-4 | 应用步骤：编辑 / 删除应用行 | 编辑回显正确；删除行生效 |
| T-5 | 应用步骤：类型重复拒绝 | 同类型两行被拒绝，文案明确 |
| T-6 | OSS 三模式 | 平台默认 / 自定义 / 不启用 三分支可选；local 环境平台默认分支的已知限制（001 F-14/L-11）核对现状 |
| T-7 | 预览步骤 | 预览成功渲染；滚动正常（内容区内部滚动）、间距无异常 |
| T-8 | 创建成功 | 走完向导创建 `rehearsalt1`；DB 落库；引导产物（分组/角色/模板/字段）符合当前契约（单 default 类别、user 2 字段） |
| T-9 | 租户切换 | 切换到新租户后工作上下文生效；组织/角色页面单「默认类别」tab |
| T-10 | 租户删除级联 | 删除演练租户；分组/用户/模板/字段/应用级联 0 残留 |

### 7.2 租户初始化模板（平台级模板管理）

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| M-1 | 管理页查询 | 加载 DB 模板内容（JSON 编辑器）、启用状态与 version 显示正确 |
| M-2 | 合法保存 | 修改内容保存成功，version 递增；再次查询内容一致 |
| M-3 | 非法内容契约拒绝 | 破坏契约（如管理员角色引用不存在的分组 / 非法 JSON）保存被拒，未落库，文案明确 |
| M-4 | 停用回落 classpath | 模板停用后，新建租户向导预览/创建使用 classpath 内置契约（分组类别回落为内置契约形态） |
| M-5 | 模板变更对新租户生效 | 恢复启用 + 内容做可辨识变更（如分组名称），新租户引导产物体现变更；验证后恢复原内容 |

### 7.3 应用管理

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| A-1 | 应用分页 / 列表 | 列表渲染正常，类型列显示字典标签 |
| A-2 | 新建应用 | `rehearsal_app1` 创建成功；类型下拉与 applicationType 字典一致 |
| A-3 | 应用编辑 | 改名 / 改类型保存成功，回显正确 |
| A-4 | 应用删除 | 删除后列表消失，DB 逻辑删 |
| A-5 | OAuth client 配置联动 | 应用详情 client 配置（回调 URI 等）可维护；非法回调 URI 被拒 |
| A-6 | secret generate / rotate / revoke | 生成 / 轮换 / 撤销闭环；列表打码展示；轮换后明文仅一次性展示 |
| A-7 | scopes 配置联动 | client scope 保存 / 更新 / 删除闭环；scope 来源 oauthScopes 字典 |
| A-8 | 发版与回滚提示 | 发版 / 回滚相关提示与现有契约一致（无误导性文案） |

### 7.4 字典管理

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| D-1 | 字典分页 / 分类 | 分页查询正常；分类列表完整 |
| D-2 | 字典项新增 | 新增 `applicationType` 演练项（`rehearsal_type`）成功 |
| D-3 | 即时生效（向导） | 租户向导应用步骤类型下拉即时包含新项 |
| D-4 | 即时生效（应用模块） | 应用管理新建应用类型下拉即时包含新项 |
| D-5 | 字典项编辑 / 删除 | 修改名称 / 删除演练项后各消费点同步消失（注意缓存行为） |
| D-6 | 分类管理 | 分类新增 / 编辑 / 删除闭环（演练分类 `rehearsal_cat`） |

### 7.5 001 定向回归

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| R-1 | 扩展属性五主体保存 / 回显冒烟 | user/organization/role/menu/station 各新建 1 条带 `rehearsal_` 属性的主体，保存落库 + 列表/树回显真实值（非僵尸状态） |
| R-2 | 用户组编码唯一 | 重复编码被拒「用户组编码已存在」 |
| R-3 | 企业信用代码长度 | 19 位被拒（`@Size(max=18)` 干净文案）；18 位创建成功 |
| R-4 | 角色 / 岗位类别 fail-closed | API 直调 role/save、station/save 携带不存在类别 → 「角色类别不合法」「岗位类别不合法」 |
| R-5 | 日志无口令明文抽查 | 后端日志 grep password/secret 等关键字，确认打码为 `******` |
| R-6 | 校验文案干净 | bean validation / DB 异常不透出原始拼接串与 SQL 原文（F-3/F-12 回归） |

## 8. 真机执行步骤

1. 登录 → 基线截图（工作租户 master）。
2. 字典管理：D-1 → D-2 → D-6；D-3/D-4 在向导与应用模块消费点验证；D-5 收尾清理演练字典项。
3. 租户初始化模板：M-1 → M-2 → M-3 → M-4 → M-5（M-4/M-5 各需一次向导预览）。
4. 租户管理：T-1 → T-9 全流程创建 `rehearsalt1`（应用步骤同时验证 T-3~T-5 与 D-3）；切换验证 T-9。
5. 应用管理：A-1 ~ A-8（在 master 租户操作演练应用与既有应用详情只读核对）。
6. 001 回归：R-1 ~ R-6。
7. 后端接口健壮性矩阵（curl 直打 + 浏览器 Network 对照）。
8. 清理：删演练应用 → 删演练字典项/分类 → 恢复模板内容 → 删演练租户（级联核对）。

## 9. 问题处理

### 9.1 分级与定位顺序

沿用 001 计划 §10.1/§10.2（P0 阻塞立即修；浏览器 Network → 前端组件 → 后端日志 → 后端代码 → 数据库）。

### 9.2 修复原则（沿用 001 计划 §10.3）

1. 不绕过后端授权和校验。
2. 不在前端手工注入租户上下文。
3. 不用数据库脏写掩盖缺陷。
4. 不破坏 BFF 会话、CSRF、OAuth 回调和错误契约。
5. 修复后必须完成真机回归和相关自动化检查。
6. P0/P1 当轮修复并回归；缓存治理 / 索引迁移 / 批量重构登记债务不实施。

## 10. 后端接口健壮性与链路分析

### 10.1 检查范围

| 接口组 | 覆盖点 |
| --- | --- |
| 租户 bootstrap / preview | `POST /admin/tenant/bootstrap`、`POST /admin/tenant/bootstrap/preview`、`GET /bootstrap/oss-options`、`GET /bootstrap/default` 及其 BFF 等价链路；幂等键 Header 注入链 |
| 租户初始化模板 | `GET / PUT /admin/tenant/bootstrap-template`（`platform:admin`）；PUT 契约校验与落库原子性 |
| 租户管理 | `POST /admin/tenant/page`、`/update`、`DELETE /delete`；切换 `/bff/change-tenant`、`/bff/context-tenant` |
| 应用管理 | `POST /admin/application/page /save /update`、`DELETE /delete`、`/getByAppId`；回调 URI 校验 |
| client / secret / scopes | `ApplicationClientSecretController`（generate/rotate/revoke/list）、`ApplicationClientScopeController`、`ApplicationClientController`、`/admin/platform/oauth-scope` |
| 字典管理 | `/admin/dict/*`（page/save/batch-save/update/delete/listByDataType(s)）、`/admin/dict_category/*`；越权与注入 |
| BFF 管理接口 | 会话、CSRF、租户上下文、业务错误信封、401/403 语义、转发 header 白名单 |

### 10.2 健壮性检查矩阵

在 001 计划 §11.2 十六项矩阵基础上，本轮逐项复查并聚焦以下增量项：

| 序号 | 检查项 | 通过标准 | 结果 |
| --- | --- | --- | --- |
| 1 | 幂等键注入链（bootstrap/preview） | `Idempotency-Key` 仅经 HTTP 边界注入（Header）；缺失被拒或规范降级；请求体注入 `requestKey` 无效（`@JsonIgnore`）；BFF 白名单透传 | 待验证 |
| 2 | 幂等键幂等语义 | 同键重复 bootstrap / preview 的行为明确（重放拒绝或幂等返回），不产生重复引导产物 | 待验证 |
| 3 | 模板 PUT 契约校验 | 非法 JSON / 契约破坏保存被拒且不落库；version 单调递增；非平台管理员被拒 | 待验证 |
| 4 | 模板停用语义 | status 停用后引导链路回落 classpath，管理页仍可读 | 待验证 |
| 5 | 应用保存回调 URI 校验 | 非法 redirect URI / URL 格式被拒，文案干净 | 待验证 |
| 6 | 字典接口越权 | 未认证 / 非 admin 访问 dict 写接口被拒；跨数据上下文不泄露 | 待验证 |
| 7 | 字典写契约 | batch-save / update / delete 对不存在行、非法 dataType 的行为明确 | 待验证 |
| 8 | 分页上限 | `size` 超大被钳制（沿用 001：钳制 100）；tenant/application/dict 分页一致 | 待验证 |
| 9 | 排序注入 | orderBy / data_type 等参数注入探测无影响（参数绑定） | 待验证 |
| 10 | 租户删除级联原子性 | 删除租户事务内级联清理；部分失败可回滚；无孤儿 | 待验证 |
| 11 | 入参校验 / 唯一约束 | 租户标识唯一、应用 appId 唯一、字典项唯一；错误文案干净 | 待验证 |
| 12 | 租户隔离 | 应用 / 字典查询按会话租户解析；不信任前端 tenantId | 待验证 |
| 13 | 授权边界 | `/admin/**` 未认证 401、CSRF 缺失 403；`platform:admin` 权限点生效 | 待验证 |
| 14 | 异常契约 | 统一业务信封；不泄露 SQL / 堆栈 / 内部路径（F-12 回归） | 待验证 |
| 15 | 日志安全 | bootstrap / 应用 / 字典链路日志无口令、secret 明文 | 待验证 |
| 16 | SQL 健壮性 | 无动态拼接；like 转义；引导产物批量写无 N+1 逐行往返 | 待验证 |

### 10.3 链路分析

| 链路 | 分析点 |
| --- | --- |
| 租户聚合初始化事务链 | `POST /admin/tenant/bootstrap` → 幂等键派生 → plan 加载（DB 模板优先 / classpath 回落）→ validate → 分组 / 角色 / 用户 / 组织 / 岗位 / 菜单 / 模板 / 字段 8 步成败路径；事务边界、部分失败回滚、重复引导防护 |
| 模板内容 JSON 解析失败回落 | `TenantBootstrapPlanLoader` DB 模板解析失败 / 校验失败 → 回落 classpath 的行为、日志级别与可见性；管理页保存侧 `validatePlan` 与加载侧校验的一致性 |
| 应用 provision 分支幂等键派生 | 向导应用步骤 → bootstrap 请求内应用分支的幂等键生成规则；重复提交 / 预览-创建两阶段键的一致性；与应用管理独立建应用的 app_id 查重关系 |
| BFF 转发 header 白名单完整性 | `FORWARDED_REQUEST_HEADERS` 白名单内容与 bootstrap / 模板管理 / 字典写接口所需的 header 对比；缺失注入通道的接口清单 |
| 租户切换与上下文 | `/bff/change-tenant` → 会话租户更新 → 管理接口租户隔离生效路径 |
| 租户删除级联 | 删除事务覆盖的表清单与顺序；应用 / client / secret / scope 等关联数据是否纳入级联 |

优化建议按 001 §11.3 八段结构登记；本轮优先修复正确性、安全性与租户隔离相关的 P0/P1。

## 11. 验收标准

- [ ] 演练矩阵 7.1 ~ 7.5 每项有明确结果（Pass / Fail / 遗留）。
- [ ] 健壮性矩阵 16 项完成并给出证据。
- [ ] 链路分析六条完成；立即修复项与后续优化建议已区分。
- [ ] P0/P1 修复完成真机回归与自动化检查。
- [ ] 浏览器真机操作、接口响应、数据库状态三者一致。
- [ ] 演练数据清理完成（`rehearsal_` 前缀可识别、可清理）。
- [ ] 报告区分 local 通过、遗留问题和后续环境边界。

## 12. 验证与证据

### 12.1 前端 / 后端 / 数据库

1. 真机浏览器完成页面操作，记录接口请求和响应摘要、控制台阻断性错误。
2. 后端日志无未处理异常；BFF 会话和租户上下文正确。
3. DB 落库与 UI 一致；删除级联 0 孤儿。

### 12.2 修复后检查

- 前端：`pnpm type-check`；受影响组件 vitest。
- 后端：Zulu-8 编译；受影响模块 surefire。
- 组件库：受影响 spec。

### 12.3 证据路径

```text
docs/rehearsals/evidence/002-tenant-application-admin/
```

截图、HAR 和完整日志默认不入库；报告遵守 rehearsals/README.md 秘密与证据规则。

## 13. 清理与回滚

1. 删除演练应用 `rehearsal_app*`、字典项 / 分类 `rehearsal_*`。
2. 恢复 `tenant_bootstrap_template` 内容与启用状态至演练前基线（version 保留递增，内容还原）。
3. 删除演练租户 `rehearsalt*` 并级联核对 0 残留。
4. 代码修复保留在工作区，不自动提交。
5. 演练前遗留数据（drill-* 应用、001 的 30 个 `rehearsal_` 模板字段）不属本轮清理范围，状态登记即可。

## 14. 结果边界

本轮通过只表示 local 功能演练通过，不代表开发环境验证、发布验收、K8s 验收或生产环境验收。
