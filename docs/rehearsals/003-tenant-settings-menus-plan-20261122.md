# 003 · 租户配置其余菜单演练计划

## 1. 基本信息

| 项目 | 内容 |
| --- | --- |
| 编号 | 003 |
| 名称 | 租户配置其余菜单全量演练 + L-1 历史 template_id 迁移评估（总览/邮件/SSO/登录/外观/社交身份源/认证流程/Scope 目录/提供方目录） |
| 环境 | local |
| 状态 | Planned |
| 计划日期 | 2026-11-22 |
| 前序演练 | [001](001-daily-management-extended-attributes-plan-20261122.md)（日常管理+扩展属性）、[002](002-tenant-application-admin-plan-20261129.md)（租户/应用/字典） |
| 后端仓库 | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/spark-iam-server`（master `ab1c5a4`+评审后续提交） |
| 前端仓库 | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/spark-user-web`（master `7d57fd5`） |
| 数据库 | `apollo_local_iam` |
| 服务入口 | `http://localhost:3000` |

002 已覆盖 租户管理、应用管理（含详情 OAuth 配置）、数据词典；001 已覆盖 扩展属性配置。本轮补齐「租户配置」侧边栏其余 9 个菜单。

## 2. 目标

1. 9 个未覆盖菜单全部真机可达、核心功能闭环或只读核验（按菜单性质分级）。
2. 每菜单至少一项 DB/接口级证据；失败路径文案干净。
3. P0/P1 当轮修复并回归；性能/缓存类登记债务。
4. 特别安全约束（§5）逐条执行并留痕。
5. **L-1（P1）历史 template_id 迁移评估**（§12 任务书）：只读盘点 + 迁移脚本草稿 + 种子 SQL 修正建议；**不执行任何数据变更**。

## 3. 范围与分级

| 菜单 | 路由 | 级别 | 本轮口径 |
| --- | --- | --- | --- |
| 配置总览 | `/tenant-settings/overview` | 冒烟 | 页面渲染、卡片/入口/跳转正确 |
| SMTP 邮件配置 | `/tenant-settings/email` | 功能闭环 | 配置校验拦截 + 保存往返 + 测试发送的干净失败（本地无 SMTP） |
| SSO 会话策略 | `/tenant-settings/sso` | 修改即恢复 | 读取原值 → 备份 → 非破坏字段修改保存 → 核对 → **恢复原值** → 复核；禁改可能导致自锁的字段 |
| 登录与账号 | `/tenant-settings/login` | 修改即恢复 | 同上（登录策略：密码策略/失败锁定等只做往返，不实际触发锁定） |
| 认证页外观 | `/tenant-settings/appearance` | 修改即恢复 | 读取 → 修改外观项保存 → 预览可达 → **reset 恢复** → 复核 |
| 社交身份源 | `/tenant-settings/identity-sources` | 功能闭环 | rehearsal_ 前缀 provider 新建（校验拦截）→ 编辑 → 删除 |
| 认证流程配置 | `/tenant-settings/flows` | 冒烟+只读动作 | 列表/图加载、validate 动作、不改图不发布 |
| OAuth Scope 目录 | `/app-identity/oauth-scope-catalog` | 功能闭环 | rehearsal_ scope 新建（校验）→ 编辑 → 删除 |
| 提供方目录 | `/app-identity/providers` | 功能闭环 | rehearsal_ 提供方新建（校验）→ 编辑 → 删除 |
| L-1 评估（数据面） | 只读 SQL + 脚本草稿 | 评估产出 | 跨租户 template_id 现状盘点、引用面清点、迁移脚本草稿（**不执行**）、种子 SQL 修正建议 |

## 4. 前置条件

沿用 002 §4（服务/库/会话均在位）。本轮额外要求：

1. SSO/登录策略修改前，DB 导出当前行（备份留痕，恢复后复核）。
2. 认证页外观 reset 前确认页面提供 reset 能力（`/admin/tenant/auth-page-profile/reset`）。
3. 社交身份源/提供方/Scope 全部使用 `rehearsal_` 前缀，收尾删除并核 DB 0 残留。

## 5. 安全约束（每步留痕）

| 约束 | 执行方式 |
| --- | --- |
| SSO/登录策略自锁风险 | 只改展示性/非会话时长字段做往返；保存后立即恢复原值；恢复后复核 DB 与页面 |
| 认证页外观影响认证页 | 修改保存 → 预览页可达即可 → reset 恢复 → 复核 |
| SMTP 凭据 | 不入文档；测试发送预期干净失败（本地无 SMTP），失败文案入证据 |
| 社交身份源凭据 | rehearsal 数据使用假 appSecret，仅验证保存路径，不验证真实第三方握手 |

## 6. 接口健壮性检查（增量）

| 序号 | 检查项 | 通过标准 |
| --- | --- | --- |
| 1 | SMTP 配置校验 | host/port/账号非法值有干净拦截；测试发送无 SMTP 时干净失败不 500 |
| 2 | SSO/登录策略保存契约 | 边界值（超长/负数/非数字）干净拒绝；恢复往返 DB 一致 |
| 3 | 外观 reset 幂等 | reset 后重复 reset 不报错；reset 后页面回默认 |
| 4 | 社交身份源唯一性 | 同类型/同 app 同名重复有干净拦截 |
| 5 | Scope 唯一性 | 重复 scope code 干净拒绝；scope 删除不影响已授权 client 的只读展示 |
| 6 | 提供方目录 | 目录项与身份源配置页联动一致 |
| 7 | 认证流程只读安全 | 冒烟操作不产生 draft/publish 副作用（DB flow 表无新增行） |

## 7. 验收标准

- [ ] 9 菜单每项有明确结果（Pass / Fail / 遗留登记）
- [ ] 安全约束 §5 每条有「修改→恢复→复核」三步留痕
- [ ] 失败路径文案干净，无 500/堆栈透出
- [ ] rehearsal_ 数据清理 0 残留
- [ ] L-1 评估三件产出齐备：现状盘点、迁移脚本草稿（未执行）、种子 SQL 修正建议；数据库 template_id 零变更
- [ ] 报告区分 local 通过与后续边界

## 8. 清理

1. rehearsal_ 社交身份源/提供方/Scope 全删（UI + DB 复核）。
2. SSO/登录/外观/邮件恢复原值（DB 复核）。
3. 代码修复保留工作区，评审后提交。

## 9. 结果边界

local 演练通过不代表 dev/发布/生产验收。

## 10. 预检记录（2026-11-22 计划轮完成，执行轮据此直接开工）

预检已完成的验证（执行轮无需重复）：

| 项 | 预检结论 |
| --- | --- |
| 配置总览（菜单1） | **已冒烟通过**：页面渲染正常；六卡前置状态留痕——SMTP 未配置（预检后为「已停用」，见下）、SSO 未配置、登录 2 种方式、外观未发布、社交身份源未配置 |
| SMTP 表单结构 | 字段齐备（地址/端口默认 587/账号/密码/传输加密 STARTTLS/发件人/状态）；密码仅写入不回显（页内明示） |
| SMTP 必填拦截 | 空保存 4 条干净拦截（地址/账号/发件人格式/端口等），无 500 |
| SMTP 保存路径 | 合法值保存成功（「邮件 SMTP 配置已保存」） |
| antdv Switch 坑 | 该页 switch 存在「裸 click 不落 v-model」问题；执行轮一律用坐标点击 + aria-checked 校验后再保存 |

预检遗留状态（执行轮开场步骤）：

1. SMTP 处于「已停用 + 演练配置（smtp.rehearsal.local）」状态——执行轮开场先走 SMTP 演练闭环，
   收尾时清空该配置恢复「未配置」（或维持停用并由部署方处置），并复核总览卡状态。
2. 其余菜单均为预检前原状，无残留。

## 11. 执行清单（执行轮按序）

1. 菜单1 总览：跳过（预检已通过），执行轮仅复核卡片状态与 SMTP 清理结果。
2. 菜单2 SMTP：完成 §3 功能闭环（含测试发送干净失败、清理恢复）。
3. 菜单3 SSO：读原值 → DB 备份 → 非破坏字段往返 → 恢复 → DB 复核。
4. 菜单4 登录与账号：同上。
5. 菜单5 认证页外观：改 → 预览可达 → reset 恢复 → 复核。
6. 菜单6 社交身份源：rehearsal_ 新建/编/删。
7. 菜单7 认证流程配置：只读 smoke + validate（DB flow 表无副作用核对）。
8. 菜单8 OAuth Scope 目录：rehearsal_ 新建/编/删。
9. 菜单9 提供方目录：rehearsal_ 新建/编/删。
10. **L-1 评估**：按 §12 任务书产出盘点结果 + `scripts/sql/v2/0014-*` 迁移脚本草稿（仅落盘不执行）+ 种子 SQL 修正建议。
11. 回归 + 报告 003 + 提交。

## 12. L-1 历史 template_id 迁移评估任务书（只读评估，不执行数据变更）

### 12.1 背景

001 演练发现：种子数据使 master 与 platform-iam 两租户的 role/menu/station 模板复用同一
template_id（同 UUID），导致字段查重跨租户串扰与 JOIN 歧义。002 已根治**新增侧**
（`PlatformTemplateProvisioningAdapter` 为每个新租户生成新模板 ID）；**历史数据**（platform-iam
租户既有行）仍未迁移。0013 起新部署不再产生该缺陷，本评估仅针对存量。

### 12.2 只读盘点清单（执行轮按序出结果）

| 序号 | 盘点项 | SQL 形态 |
| --- | --- | --- |
| 1 | 跨租户复用现状 | `SELECT template_id, COUNT(DISTINCT tenant_id) t, GROUP_CONCAT(DISTINCT tenant_id) FROM sys_template GROUP BY template_id HAVING t > 1` |
| 2 | 受影响行明细 | 上述 template_id 对应的 `sys_template` 全行（tenant_id/template_code/template_name/is_delete） |
| 3 | 字段挂靠面 | `sys_template_field` 按 template_id 的行数分布（迁移需同步改写的行数） |
| 4 | 其他引用面 | 全库 grep `template_id` 外键/消费（user attribute 走 field_code 不带 template_id；须核实无其他表/代码按 template_id 直查非本租户行） |
| 5 | 代码消费面 | 后端按 template_id 查询的入口（template-field/list、字段查重、模板 provisioning）是否全部带租户过滤——确认「改 ID 后行为不变」的前提 |

### 12.3 迁移脚本草稿要求（产出文件，不执行）

1. 落点 `scripts/sql/v2/{mysql,postgresql}/0014-historic-template-id-migration.sql`（幂等）。
2. 逻辑：对每个跨租户复用的 template_id，保留先建租户（或 master）原 ID，为其余租户行生成新
   UUID，并同步 `UPDATE sys_template_field SET template_id=<新ID>`；单事务；前后行数断言。
3. 幂等口径：以「同 template_id 跨租户」为检测条件，迁移后重复执行=0 行变更。
4. 回滚说明：迁移前备份受影响行（脚本内置临时备份表或导出清单）。
5. 配套：执行后无需清缓存项核对（模板/字段读取是否走 TTL=-1 缓存族，若有列出 DEL 清单）。

### 12.4 种子 SQL 修正建议

盘点 `iam-deploy/spark-iam-server/{dev,local}/` 整库脚本中 platform-iam 三模板的种子行，
给出「每租户独立 template_id」的修正建议（可一并并入下一次 deploy-config 重发）。

### 12.5 边界

- 本任务**不执行**迁移脚本、不改任何业务数据；脚本是否执行由用户裁决。
- platform-iam 为生产镜像租户（省统一登录），评估结论需单独标注生产执行风险。
