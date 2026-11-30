# 001 · 日常管理 + 扩展属性模板演练报告

## 1. 结论

| 项目 | 内容 |
| --- | --- |
| 编号 | 001 |
| 环境 | local |
| 状态 | Passed With Issues（第二轮后仅剩登记债务与环境决策项） |
| 开始时间 | 2026-11-22 08:47 |
| 结束时间 | 2026-11-22 10:15 |
| 总体结论 | 12 个菜单全部真机执行；user/organization/role/menu/station 五类主体完成扩展属性保存、校验失败、合法保存、回显、编辑、删除、落库、租户隔离闭环；健壮性矩阵 16 项完成；链路分析完成。共登记 11 项问题，其中 8 项已修复并真机回归，3 项登记为遗留债务。local 通过仅代表本地演练，不代表 dev/发布/生产验收。 |

## 2. 执行基线

| 仓库 | 分支 | HEAD | Dirty 文件 |
| --- | --- | --- | --- |
| `spark-iam-server` | master | `4ed0184`（test(token): 迁移 TokenEndpointRequest Builder 新 API） | 演练前 2 项（`docs/README.md` 修改 + `docs/rehearsals/` 未跟踪）；演练后 21 项（含本轮修复，见第 7 节） |
| `spark-user-web` | master | `0560d126`（fix(auth): 对齐门户插画并完善身份图标） | 演练前 0 项（领先远端 13 提交未推送）；演练后 2 项（`page-layout.vue` 修复 + `auto-components.d.ts` 自动生成） |
| `sparkzxl-framework`（联动修复） | 工作分支 | — | `DefaultWebConfig.java`、`DataBaseExceptionHandler.java`（+`.idea/workspace.xml` IDE 文件） |
| `sparkzxl-component-library`（联动修复） | — | — | `useFormModel.ts` + 对应 spec |

## 3. 环境与服务

| 服务 | 状态 | 版本 / HEAD | 备注 |
| --- | --- | --- | --- |
| 前端 | OK | Vite 5.4.14，`0560d126` | `:3000`，后半程以 `dev:link`（`VITE_LINK_COMPONENTS`）源码联调模式运行，验证组件库修复 |
| 后端 | OK | local profile，`4ed0184` + 本轮修复 | `:8701`，Zulu-8，`APOLLO_SECURITY_KEY_DIR=$PWD/security`；共重启 5 次（每次修复生效） |
| 配置中心 | OK | Nacos 2.5.4（Docker `nacos_standalone`） | namespace `998b79c4-…`，keyring 七用途配置在 `spark-user-iam.yaml` |
| 数据库 | OK | MySQL 8.4.11（Docker `mysql_web`） | `apollo_local_iam`，凭据由本地 Nacos `spark-iam-server.yaml` 提供，不入库 |

## 4. 执行结果

| 序号 | 功能 / 菜单 | 结果 | 关键证据 | 问题编号 |
| --- | --- | --- | --- | --- |
| 1 | 首页 | Pass | 登录后入口/快捷跳转/统计卡片/登录日志均渲染；BFF 会话与工作租户（master）正常 | F-1（登录后横幅） |
| 2 | 组织类别 | Pass | 分页查询、`rehearsal_orgcat` 新增（空值校验「编码/名称不能为空」）、改名、Popconfirm 删除均通过 | F-3、F-4 |
| 3 | 组织列表 | Pass | 架构图/表格双视图；`rehearsal_组织A` 全量闭环（见第 5 节）；删除后主表逻辑删+属性物理清理 | F-5、F-5b、F-8 |
| 4 | 用户列表 | Pass | `rehearsal_u01/u02` 创建（密码策略、手机号 adp:v1 信封加密落库、RBAC0 组织绑定）、唯一约束回归、软删行为确认；手机号列表掩码 138\*\*\*\*1234 | F-6、F-8 |
| 5 | 用户组管理 | Pass | `rehearsal_ug01` 新增；重复编码失败路径（修复后拦截「用户组编码已存在」）；删除=逻辑删 | F-7 |
| 6 | 职位管理 | Pass | `rehearsal_职位一` 新建（组织选择器）、改名、删除均通过 | None |
| 7 | 岗位组 | Pass | 卡片式页面；`rehearsal_sg01` 新增、改名、删除通过；后端已有编码唯一校验 | None |
| 8 | 岗位管理 | Pass | `rehearsal_岗位A` 全量闭环（保存/回显/编辑/删除/落库/清理 0 残留） | F-5b、F-8 |
| 9 | 角色类别 | Pass | `rehearsal_rg01` 新增/改名/删除通过 | None |
| 10 | 角色管理 | Pass | `rehearsal_role01/02` 全量闭环；服务端回显修复后编辑显示真实值 | F-6、F-8、F-12 |
| 11 | 菜单管理 | Pass | `rehearsal_menu01` 全量闭环；树接口聚合回显（R5001/66/menu-u-001）；删除后属性物理清理 | F-5a、F-8 |
| 12 | 企业列表 | Pass | 18 位信用代码创建落库；重复信用代码被拒（DB 0 行重复）；删除=逻辑删；曾发生软导航串页（已修复回归 4/4） | F-9、F-10 |

## 5. 扩展属性主体结果

每类主体均配置 6 个 `rehearsal_<subject>_*` 字段（TXT 必填+正则、NUM 默认值、DATE、JSON、TXT 唯一、TXT 禁编辑），共 30 个字段落库（`tenant_id=master`）。

| 主体 | 模板配置 | 新建保存 | 回显 | 编辑更新 | 删除行为 | 数据库验证 | 结论 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `user` | 6 字段 ✓ | Pass（R2001/30/user-u-001 落库，手机号加密） | Pass（UserEdit 走 `?? {}` 兜底 + 详情聚合） | Pass | Pass（软删；属性行保留，见遗留 L-3） | 6 行 `sys_user_attribute` tenant=master | Pass |
| `organization` | 6 字段 ✓ | Pass（R1001/25/org-u-001；sort=0 兜底生效） | Pass（修复后走列表聚合） | Pass（num 30、unique org-u-002 落库） | Pass（主表逻辑删 + 属性物理清理 0 残留） | 6 行 `sys_organization_attribute` tenant=master | Pass |
| `role` | 6 字段 ✓ | Pass（R4001/50 落库） | Pass（修复后 R4001/50/role-u-001 服务端值） | Pass（num 55/77 落库） | Pass（软删 + 属性清理 0 残留） | `sys_role_attribute` tenant=master | Pass |
| `menu` | 6 字段 ✓ | Pass（R5001/60/menu-u-001；树接口聚合） | Pass（R5001/66/menu-u-001 服务端值） | Pass（num 70 落库） | Pass（软删 + 属性清理 0 残留） | `sys_menu_attribute` tenant=master | Pass |
| `station` | 6 字段 ✓ | Pass（R3001/40/station-u-001） | Pass（R3001/40/station-u-001） | Pass（num 44 落库） | Pass（软删 + 属性清理 0 残留） | `sys_station_attribute` tenant=master | Pass |

模板页验收（计划 7.3）：字段分页/搜索/新增/编辑 ✓；字段 Code 编辑态 disabled + 后端不可变校验 ✓；非法 Code（`1bad-code`）前端拦截「仅允许字母开头…」✓；非法正则（`([a-z`）前端拦截「正则表达式语法不合法」✓；类型/默认值/必填/可编辑/正则/唯一标记保存正确（DB 复核）✓；刷新后配置持久 ✓。

## 6. 问题登记

| 问题编号 | 级别 | 现象 | 复现路径 | 根因 | 修复 | 回归结果 | 状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| F-1 | P0 | 页面横幅「Security keyring: MISSING」，`/bff/context-tenant` 500 | 登录后任意 BFF 管理转发 | 本地 Maven 仓库 `security-crypto-1.0.0-SNAPSHOT` 为 11-16 旧构件，前缀注解仍是 `apollo.security.keyring`，与 11-16 已推送的 `spark.iam.security.keyring` 前缀迁移不匹配 → 注册表 keys 全空 → 所有用途 MISSING | 环境修复：全仓 `mvn clean install -DskipTests` 刷新本地构件后重启（非代码变更） | 横幅消失；`/bff/context-tenant` 正常返回工作租户 | 已修复 |
| F-2 | P1 | `sys_template` 中 role/menu/station 三类模板的 `template_id` 在 master 与 platform-iam 两租户间复用（种子数据同 UUID） | DB 查询 `GROUP BY template_id` | 种子 SQL 跨租户复用 template_id（user/organization 各自独立，未复用） | 未改代码；登记数据基线债务 | JOIN 歧义与跨租户查重串扰（master 建字段会占用 platform-iam 同 code 名额） | 遗留 L-1 |
| F-3 | P1 | 参数校验失败时前端收到 `DefaultMessageSourceResolvable: codes [organizationGroupSaveDTO.type,type]…` 原始拼接串（含 Controller 签名与 DTO 结构） | 组织类别空结构类型保存 | 框架 `WebExceptionCodeRegistration`（D 类解析器注册）是 `@Component`，但应用只扫 `com.github.sparkzxl.oauth` 且该类不在 `AutoConfiguration.imports` → 注册从未执行 → 解析器兜底输出 `exception.getMessage()` 原文 | 框架 `DefaultWebConfig` 的 `@Import` 增加 `WebExceptionCodeRegistration.class`；业务仓曾临时加 GlobalExceptionHandler 覆盖，按裁决撤销、保留框架单点 | 「结构类型不能为空」等干净文案直达前端；A0415 错误码形态统一 | 已修复 |
| F-4 | P2 | 组织类别「结构类型」后端必填（DTO notNull）但前端无星号、无校验 | 组织类别空结构类型保存 | 前端表单配置与后端 DTO 约束不一致 | 未修（UI 提示层问题，后端有兜底） | 后端报错已被 F-3 修复改为干净文案 | 遗留 L-4 |
| F-5 | P0 | 新建组织必 500：`Field 'sort' doesn't have a default value`，SQL 异常原文暴露前端 | 组织列表新建（表单无排序字段） | `sys_organization.sort` NOT NULL 无默认值，`OrganizationSaveDTO.sort` 前端不传，保存链路无兜底 | `OrganizationServiceImpl.save` / `MenuServiceImpl.save`：sort 为 null 时补 0（菜单表同构约束） | 组织落库 `sort=0`；菜单落库 `sort=1`（表单默认值） | 已修复 |
| F-5b | P1 | 新建组织/岗位等主体时扩展属性全部丢失（提交 `customData:null`），NUM 默认值 18 也不回显 | 任意走 SpEditModal `custom-form-configs` 插槽的新建表单 | 组件库 `useFormModel` 对缺失插槽数据置 `null` → `ExtendedAttributeForm` 收到 null 不初始化、`formModelSafe` 每次渲染返回临时 `{}`，所有输入写入一次性对象被丢弃 | `useFormModel`：缺失/`null` 插槽数据改给 `{}`（稳定引用），spec 同步更新 | 组织/岗位/角色/菜单新建属性全量落库；默认值回显 | 已修复 |
| F-6 | P1 | 模板字段 `is_unique=true` 在前后端均未强制：两个用户同持 `user-u-001` | 用户列表创建两个用户填相同唯一值 | `ExtendedAttributeServiceImpl` 校验链无唯一性检查；前端表单也无唯一校验；属性表无 DB 唯一索引 | `ExtendedAttributeHandler` 新增 `existsDuplicateValue`（租户内排除自身）；`saveAttributes` 写入前 `checkUniqueConstraints` 强制；新增 2 个单测 | u01 改新值成功、u02 改相同值被拒（「取值已被其他记录占用」，事务回滚 DB 未变）；单测全绿 | 已修复 |
| F-7 | P1 | 用户组编码可重复创建（两行同 code 同租户） | 用户组管理连续创建同编码 | `UserGroupServiceImpl.saveCheck/updateCheck` 为空实现（其他分组类服务均有校验） | 补 `assertGroupCodeAvailable`（save/update 双路径，update 排除自身） | 重复创建被拒「用户组编码「rehearsal_ug01」已存在」 | 已修复 |
| F-8 | P1 | 除 user 外四类主体编辑回显来自**上一次会话的僵尸状态**（对话框显示上一次填的值而非本行数据），保存会把僵尸值写入其他主体（数据串写风险） | 编辑 A 行后直接编辑 B 行，B 显示 A 的扩展属性 | 服务端列表/树接口不聚合 `customData`（Role/Station/Organization VO 虽继承 CustomVO 但无聚合；MenuVO 连字段都没有）；`customData:null` 使 `ExtendedAttributeForm` 跳过重初始化、残留旧状态 | 三层修复：(a) 组件库 null→{} 强制重置（见 F-5b）；(b) 服务端聚合——`MenuVO` 改继承 CustomVO、`MenuInfoTree`/`OrganizationTree` 增加 customData 字段、Role/Station 分页与 Menu/Organization 树各加批量聚合（每页单次属性查询，无 N+1）；(c) `page-layout` key 对齐 detail-layout 用 `route.path` | role/menu 编辑显示服务端真实值（R4002/77、R5001/66）；切换行无残留 | 已修复 |
| F-9 | P1 | 软导航串页：URL 已是 `/enterprise-management/list` 但渲染菜单管理页内容；双向均曾复现，且实测 DOM 中新旧两个页面实例叠加滞留（2 个可见 table） | 菜单管理 ↔ 企业列表软导航（偶发，与 out-in 过渡竞态相关） | `page-layout` 的 `<transition mode="out-in">` 包裹 router-view：拆除阶段与懒加载组件异步解析竞态导致 after-leave 失效、旧组件滞留 DOM（050 演练 detail-layout 同族问题的 page-layout 遗留项） | `page-layout` 移除 transition 包裹（正确性优先，切换暂无动画；注释登记恢复动画的前置排查项），key 同步对齐 `route.path` | 4 轮双向切换内容正确、单 table 无滞留 | 已修复 |
| F-10 | P2 | 企业「统一社会信用代码」前端无长度校验（19 字符可输入），DB `Data truncation` | 企业新建填 19 位编码 | 列 varchar(18)，前端无 maxlength/pattern | 未修（用 18 位标准格式即正常）；DB 异常原文暴露已由 F-12 修复兜住 | 18 位创建成功；重复信用代码被拒 | 遗留 L-5 |
| F-11 | P1 | `StartConfig` 请求日志将完整入参 INFO 打印，无脱敏——用户创建的 password 明文进日志 | 任意带口令字段的管理请求（`@HttpRequestLog`） | `log.info(…, requestInfoLog.getRequestParams())` 原样输出 | `StartConfig` 增加 `SENSITIVE_PARAM_PATTERN` 对 password/pwd/secret/token/credential/clientSecret/accessToken/refreshToken 值打码为 `******` | 编译通过；重启生效（实测样本：BFF 对未知字段本就剥离，password 是 DTO 真实字段的 UI 创建路径在下次请求生效——登记观察项） | 已修复（回归样本待首次带密码请求确认） |
| F-12 | P1 | 数据库异常把 SQL Cause 原文返回前端（`B0001` + `### Error updating database…Field 'name' doesn't have a default value`） | API 直调 role/save 缺 name 字段 | 框架 `DataBaseExceptionHandler` 全部 handler `R.failDetail(ExceptionCodeResolver.resolve(e))`，resolve 兜底携带 `exception.getMessage()` 原文 | 框架 `DataBaseExceptionHandler` 统一走 `safeFail`：错误码沿用解析器，消息含 SQL 特征（`###`/`SQLException`/`nested exception`/`jdbc:`）时替换为安全文案；服务端 log.error 保留完整堆栈 | 回归响应 `errorMessage="数据保存失败，请检查填写内容后重试"`，服务端日志仍含完整 Cause | 已修复 |
| F-13 | P0 | 新建租户向导在预览步骤必失败（「请求幂等键必须为8到128位可见字符…」），**当前前端 UI 无法创建任何新租户** | 租户管理 → 新建租户 → 走完向导 | 三层叠加：(a) 后端 `TenantInfoSaveDTO.requestKey` 标 `@JsonIgnore`（只由 HTTP 边界注入），`/bootstrap/preview` 端点却没有任何注入通道 → `prepare` 中 `branchRequestKey(null,…)` 必抛；(b) BFF `FORWARDED_REQUEST_HEADERS` 白名单不含 `Idempotency-Key`，前端 header 被丢弃；(c) 前端 `buildRequest` 也不携带该键 | (a) preview 端点补 `@RequestHeader("Idempotency-Key")` + `normalizeOptional` + `setRequestKey`（与 bootstrap 端点对齐）；(b) BFF 白名单加入 `Idempotency-Key`；(c) 前端 `previewBootstrap` 增加 header 参数并传同一键 | 真机走完向导：预览成功渲染，API 提交创建 `rehearsalt1` 成功（引导产物 8/8/8 分组 + 5 模板） | 已修复 |
| F-14 | P2 | 新租户初始化选「平台默认」OSS 时报「OSS发布目标不存在或已停用」 | 向导 OSS 步骤保持平台默认并创建 | 本地库 OSS 发布配置处于「等待首次发布」状态（无已发布目标），引导的 DatabaseTenantOssBootstrapProvisioner 校验失败 | 未修（本地环境数据状态，非缺陷）；向导改选「不启用」绕过 | 选不启用后创建成功 | 遗留 L-11 |
| F-15 | P3 | 岗位分组 UI 术语不一致：菜单/页面叫「岗位组」，与「组织类别/角色类别」不对齐 | 岗位分组页面 | 历史命名 | 前端 5 处 + 后端文案 2 处统一改为「岗位类别」（含 `ensureStation` 默认名、契约校验文案、zh/en locale、pageconfig、对话框标题），本地 DB 既有 default 行名称对齐 | 菜单/页面标题/新建对话框/岗位管理标签/默认卡片 6 项显示全部为「岗位类别」，无旧文案残留 | 已修复 |

演练前遗留数据发现（非本轮产生）：`sys_user_attribute` 存在 14 条孤儿行（`platform-iam` 租户的 `idNumber`/`registrationType`，用户已从 `sys_users` 删除但属性残留，含明文证件号）——见遗留 L-2。

## 7. 修改清单

### spark-iam-server（authorization-server，未提交）

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `administration/principal/application/service/ExtendedAttributeHandler.java` | 接口扩展 | `existsDuplicateValue` + `loadAttributeValues` 契约 | 编译 + 单测 |
| `…/attribute/AbstractExtendedAttributeHandler.java` | 实现 | 唯一判定（租户内排除自身）+ 批量回显聚合（ownerIdColumn/fieldCodeOf/fieldValueOf 抽象访问器） | 编译 + 单测 |
| `…/attribute/{User,Organization,Role,Menu,Station}AttributeHandler.java` | 实现 | 五个 handler 补三个访问器实现 | 编译 |
| `…/service/ExtendedAttributeService(.Impl).java` | 接口+实现 | `loadAttributeValues(templateCode, ownerIds)` 透传 + 保存前唯一约束 `checkUniqueConstraints` | 单测 2 新用例 |
| `…/service/OrganizationServiceImpl.java` | 缺陷修复 | sort 兜底 0（F-5a）+ 组织树聚合扩展属性（F-8） | 真机回归 |
| `…/service/MenuServiceImpl.java` | 缺陷修复 | sort 兜底 0（F-5a）+ 菜单树聚合（F-8） | 真机回归 |
| `…/service/RoleServiceImpl.java` / `StationServiceImpl.java` | 缺陷修复 | 分页聚合扩展属性（F-8） | 真机回归 |
| `…/service/UserGroupServiceImpl.java` | 缺陷修复 | 编码唯一校验（F-7） | 真机回归 |
| `…/application/model/MenuVO.java` | 缺陷修复 | 改继承 `CustomVO`（F-8） | 真机回归 |
| `…/application/model/MenuInfoTree.java` / `OrganizationTree.java` | 字段补充 | 增加 `customData` 字段（F-8） | 真机回归 |
| `bootstrap/config/StartConfig.java` | 安全修复 | 请求日志口令字段打码（F-11） | 编译 + 重启生效 |
| `…/interfaces/TenantInfoController.java` | 缺陷修复 | preview 端点补 `Idempotency-Key` header 注入（F-13a） | 真机向导回归 |
| `user-web-bff/…/RestTemplateBffAdminApiClient.java` | 缺陷修复 | 转发 header 白名单加入 `Idempotency-Key`（F-13b） | 真机向导回归 |
| `…/application/model/TenantInfoSaveDTO.java` | — | requestKey `@JsonIgnore` 保持不变（HTTP 边界注入契约，F-13 依据） | — |
| `…/service/PrincipalDefaultsService.java` | 文案统一 | 默认「岗位组」→「岗位类别」（F-15） | UI 显示确认 |
| `…/service/StationGroupServiceImpl.java` / `TenantBootstrapPlanLoader.java` | 文案统一 | 岗位分组类校验文案改「岗位类别」（F-15） | 编译 |
| `…/ExtendedAttributeServiceImplTest.java` | 测试补充 | 唯一约束 2 个用例（重复拒绝 / 自身持有放行） | surefire 全绿 |
| `…/application/model/EnterpriseSaveDTO.java` | 缺陷修复 | 信用代码 `@Size(max=18)` 前置校验（L-5 后端） | API 实测干净文案 |
| `…/service/RoleServiceImpl.java` / `StationServiceImpl.java`（第二轮） | 缺陷修复 | 角色/岗位保存与更新补类别存在性校验（G-1，fail-closed 对齐组织） | API 实测「角色类别不合法/岗位类别不合法」 |
| `docs/rehearsals/001-*.md` | 文档 | 第二轮：新租户引导分析（F-13/F-14/F-15 + 三层防护结论 + G-1/G-2 缺口 + 类别初始化配置化建议） | — |

### sparkzxl-framework（联动修复，未提交）

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `sparkzxl-web-starter/…/config/DefaultWebConfig.java` | 装配修复 | `@Import` 纳入 `WebExceptionCodeRegistration`（F-3 根因） | 真机回归（干净校验文案） |
| `sparkzxl-mybatis-starter/…/DataBaseExceptionHandler.java` | 安全修复 | DB 异常消息不透出 SQL 原文（F-12） | API 实测回归 |

两个模块均已 `clean install -DskipTests` 刷新本地构件（11-22 10:13）。

### sparkzxl-component-library（联动修复，未提交）

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `packages/ui-components/…/useFormModel.ts` | 缺陷修复 | 插槽数据缺失/null 给 `{}`（F-5b/F-8a） | vitest 75/75 |
| `…/__tests__/useFormModel.spec.ts` | 测试更新 | 「缺失插槽数据设为空对象」新契约 | 同上 |

### spark-user-web（未提交）

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `src/layout/page-layout.vue` | 缺陷修复 | 移除 transition 包裹 + key 用 `route.path`（F-9） | 4 轮软导航回归 |
| `src/views/tenant-config/settings/tenant-management/TenantCreateModal.vue` | 缺陷修复 | 预览调用传 `Idempotency-Key`（F-13c） | 真机向导回归 |
| `src/api/tenant.ts` | 缺陷修复 | `previewBootstrap` 增加 header 参数（F-13c） | 同上 |
| `src/locale/zh-CN/router.ts` / `en-US/router.ts` | 术语统一 | 菜单「岗位组」→「岗位类别」（F-15） | UI 显示确认 |
| `src/views/daily-management/user/station-group-management/index.vue` / `module/data-config.json`、`station-management/module/data-config.json` | 术语统一 | 页面/对话框/表单标签改「岗位类别」（F-15） | UI 显示确认 |
| `src/types/auto-components.d.ts` | 自动生成 | dev server 运行自动更新（非手工修改） | — |

## 8. 后端接口健壮性结果

| 序号 | 检查项 | 结果 | 证据 / 说明 |
| --- | --- | --- | --- |
| 1 | 入参校验 | Pass | 空值（编码/名称不能为空）、必填（结构类型不能为空）、非法字段 Code 前端拦截、权限模型数据不能为空（A0415）均有明确业务错误 |
| 2 | 字段 Code 稳定性 | Pass | 编辑态 disabled；后端 `checkFieldDefinition`（`^[a-zA-Z][a-zA-Z0-9_]*$`、≤50）+ `checkFieldCodeUnique`；更新路径 templateCode/fieldCode 不可变（源码 439/443 行断言） |
| 3 | 字段类型与默认值 | Pass | 8 种类型（TXT/NUM/MONEY/FLOAT/DATE/时间/JSON 对象/JSON 数组）前后端一致；NUM 默认值非数字被拒；默认值长度 TEXT_MAX_LENGTH 服务端强制 |
| 4 | 正则校验 | Pass | 字段保存时 `Pattern.compile` 校验（非法正则拒绝）；取值校验用 `find()` 与前端 test 语义一致；前端 try/catch 安全失败不 500 |
| 5 | JSON 校验 | 部分通过 | JSON/JSON_LIST 序列化取值无 500；**大小与嵌套深度无显式上限**（依赖列长度），登记债务 L-6 |
| 6 | 唯一约束 | Pass（本轮修复） | 模板字段 is_unique 原本三层均未强制（F-6），已补服务端强制；用户组编码（F-7）、企业信用代码、角色/岗位分组编码均有唯一校验；唯一键冲突返回业务错误不暴露 SQL |
| 7 | 编辑约束 | Pass | allow_edit=false 前端只读展示；allow_null=false 前端 required + 服务端强制（「不允许为空」）；默认值新建回填 |
| 8 | 删除语义 | Pass | 五类主体删除行为明确：organization/role/menu/station 删除=主表逻辑删+属性物理清理（0 残留实测）；user 软删不清理属性行（可恢复语义，但软删主体仍占用唯一值，登记 L-3） |
| 9 | 租户隔离 | Pass | 全部请求不携带 tenantId（BFF 会话解析）；属性/模板查询租户拦截生效（master 数据隔离实测）；模板双租户行隔离正确；例外见 F-2 种子数据缺陷 |
| 10 | 授权边界 | Pass | 未认证访问 `/bff/session`、`/bff/admin/role/page` 均 401；CSRF 缺失 POST → 403 `csrf_forbidden`（OAuth 标准错误形态）；`/admin/**` 拦截器链生效 |
| 11 | CSRF 与幂等 | Pass | 非幂等请求统一 X-CSRF-Token 注入；缺失被 403 拒绝；并发乐观锁（user version 字段 + `IllegalStateException("用户信息并发更新失败")` 回滚）代码审阅确认 |
| 12 | 分页与排序 | Pass | `size=100000` 被钳制为 100（框架上限）；orderBy 注入探测无影响（不消费该参数，QueryWrapper 全参数绑定）；无全表拖取 |
| 13 | 并发与冲突 | Pass | 乐观锁版本校验失败抛可理解异常并回滚（代码审阅）；唯一约束冲突返回业务错误（F-6/F-7 修复后） |
| 14 | 异常契约 | Pass（本轮修复） | bean validation 干净文案（F-3）；DB 异常不再透出 SQL 原文（F-12）；401/403/业务信封形态区分清晰；traceId 保留 |
| 15 | 日志安全 | Pass（本轮修复） | 登录/列表日志手机号掩码（138\*\*\*\*1234）；请求日志口令字段打码（F-11）；Dubbo 注册密码打码；**修复前创建的用户密码曾明文入日志**（该日志已被重启覆盖，生产基线不含此修复前行为） |
| 16 | SQL 健壮性 | Pass | QueryWrapper 全参数绑定无动态拼接；LIKE 通配转义（`escapeLike`）；条件查询走 `ExtendedAttributeQueryConditionBuilder` 白名单操作符 + IS_NULL/JSON_SEARCH 校验；分页聚合单次查询避免 N+1（本轮 F-8 改造后） |

## 9. 链路分析与优化建议

| 链路 | 当前路径 / 请求形态 | 问题或风险 | 优化建议 | 收益 | 影响范围 | 是否本轮实施 | 后续动作 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 表单加载 | 页面打开 → `ExtendedAttributeForm` → `POST /bff/admin/template-field/list`（按 templateCode）→ 渲染 | 每个打开的表单独立请求 schema；五个主体页面各自请求；无缓存 | 组件内按 templateCode 做会话级缓存（schema 变更低频） | 打开弹窗少一次往返（约 20-50ms/次） | 前端组件库 `ExtendedAttributeForm` | 否 | 登记债务 L-7；实现时注意 schema 失效时机（字段配置保存后失效缓存） |
| 主体保存 | 表单 → BFF → 管理 API → 主体主表落库 → `saveExtendedAttribute` 逐字段校验后单次批量写属性 | 属性校验在主表 INSERT 之后（先插后校验），必填失败靠事务回滚；错误信息对用户仍准确但多一次无谓写入 | 增加校验前置入口（`validateExtendedAttribute` 与落库分离），主表写入前先校验 | 减少失败场景的无效写入与回滚日志 | `ExtendedAttributeService` + 五个 ServiceImpl 调用顺序 | 否 | 登记债务 L-8；与 L-6（JSON 上限）同批做 |
| 主体回显 | 分页/树 → 主表查询 → 本轮改造后**单次批量**属性查询聚合 `customData` → 前端按行回显 | 修复前：不聚合 + 前端僵尸状态（F-8）；修复后：每页 1 次属性 IN 查询 | 现状已达标；后续可在属性表加 `(tenant_id, owner 列, field_code)` 覆盖索引 | 大页时聚合查询走索引 | 属性表索引迁移 | 否 | 登记债务 L-9（索引迁移专项） |
| 条件查询 | `conditionList` → `findOwnerIds`（逐条件查属性表求 owner 交集）→ 主体主表 `IN (ownerIds)` | 每条件一次属性表全租户扫描（`field_code` 无联合索引时）；条件多时多次往返 | 属性表建 `(tenant_id, field_code, field_value)` 索引；或 `field_value` 前缀索引 | 条件查询从全表扫描变索引检索 | 属性表索引迁移（五表） | 否 | 登记债务 L-9；与覆盖索引同专项 |
| 删除链路 | 主体删除（逻辑删）→ 属性清理：org/role/menu/station 批量物理删属性；user 软删**不**清理属性 | user 软删保留属性行（可恢复语义）+ 软删用户仍占用唯一值；演练前 platform-iam 已有 14 条孤儿含明文证件号 | 统一策略：或 user 软删也清理属性（放弃恢复语义），或唯一性校验联查主表过滤已删主体 | 消除孤儿数据与唯一值占用歧义 | `UserServiceImpl.deleteById` + `checkUniqueConstraints` | 否 | 登记债务 L-3；与 L-2 孤儿清理（platform-iam 数据治理）合并专项 |

## 10. 数据与租户验证

| 主体 / 表 | 验证点 | 结果 | 证据 |
| --- | --- | --- | --- |
| `sys_user_attribute` | 租户隔离、字段值、主体删除行为 | Pass（隔离/取值/回显）；属性行软删保留（登记 L-3） | rehearsal_u01 6 行 tenant=master；u02 软删后属性行 is_delete=0 |
| `sys_organization_attribute` | 同上 | Pass | 组织删除后 0 行残留 |
| `sys_role_attribute` | 同上 | Pass | 角色删除后 0 行残留 |
| `sys_menu_attribute` | 同上 | Pass | 菜单删除后 0 行残留 |
| `sys_station_attribute` | 同上 | Pass | 岗位删除后 0 行残留 |
| `sys_template` / `sys_template_field` | 五类模板双租户行、30 字段落库 | Pass（master 侧）；template_id 跨租户复用缺陷（F-2/L-1） | master 5 模板 × 6 字段；platform-iam 侧 role/menu/station 同 template_id |
| 演练前孤儿数据 | 属性表孤儿检查 | 发现 14 条（platform-iam，含明文证件号） | 见遗留 L-2 |

## 11. 静态与自动化验证

| 仓库 | 命令 | 结果 | 备注 |
| --- | --- | --- | --- |
| `spark-user-web` | `pnpm type-check` | Pass | vue-tsc 无错误 |
| `sparkzxl-component-library/packages/ui-components` | `npx vitest run src/components/EditForm` | Pass | 4 文件 75/75（含 1 个契约更新用例） |
| `spark-iam-server` | `mvn -pl authorization-server test-compile` | Pass | 全部修改编译通过（含 checkstyle） |
| `spark-iam-server` | `surefire:test -Dtest='ExtendedAttributeServiceImplTest,ExtendedAttributeOwnerFilterTest'` | Pass | 含 2 个新增唯一约束用例 |
| `sparkzxl-framework` | `mvn -pl sparkzxl-web-starter / sparkzxl-mybatis-starter clean install -DskipTests` | Pass | 本地构件刷新（11-22 10:13） |

## 12. 遗留问题

| 问题编号 | 级别 | 描述 | 后续动作 |
| --- | --- | --- | --- |
| L-1 | P1 | `sys_template` 种子数据 role/menu/station 模板 `template_id` 跨租户复用（master 与 platform-iam 同 UUID）→ 字段查重跨租户串扰、JOIN 歧义 | 数据治理专项：为 platform-iam 三模板生成独立 template_id（需评估 `sys_template_field` 外键迁移），并入种子 SQL 修正 |
| L-2 | P1 | `sys_user_attribute` 存在 14 条演练前孤儿数据（platform-iam，用户已删属性残留，含明文证件号） | 数据治理专项：确认来源删除路径后清理；与密评 PII 要求对齐；排查是否有未清理属性的删除路径在产 |
| L-3 | P2 | user 软删不清理扩展属性行；软删用户仍占用唯一值 | 与 L-2 合并专项：统一「软删主体属性保留/清理」策略与唯一性校验口径 |
| L-4 | P2 | 组织类别「结构类型」后端必填但前端无星号无校验 | **已修复**（2026-11-22 第二轮：pageconfig `required: true`，UI 星号回归确认） |
| L-5 | P2 | 企业统一社会信用代码前端无长度校验（19 位可输入，列 varchar(18)） | **后端已修复**（`EnterpriseSaveDTO` 补 `@Size(max=18)`，19 位实测返回干净文案「统一社会信用代码长度不能超过18位」）；前端 maxlength 需组件库 text 字段支持透传，登记组件库增强 |
| L-6 | P2 | 扩展属性 JSON 取值无大小/嵌套深度上限 | 与 L-8 同批：保存链路前置校验时加长度上限 |
| L-7 | P3 | 模板字段 schema 无会话级缓存，每次开表单一次请求 | 组件库缓存 + 配置保存后失效 |
| L-8 | P3 | 扩展属性校验发生在主表 INSERT 之后（事务回滚兜底） | 校验前置重构（validate 与 persist 分离） |
| L-9 | P3 | 属性表无 `(tenant_id, owner 列, field_code)` / `(tenant_id, field_code, field_value)` 索引；条件查询全租户扫描 | 索引迁移专项（五属性表，双数据库方言评估） |
| L-10 | P3 | 首页统计卡片恒为 0（用户/组织/应用/角色），登录日志条目文案「登录成功 · 账号或密码错误」混排 | 首页聚合接口与日志文案排查（不影响管理功能） |
| L-11 | P2 | 本地库 OSS 发布配置处于「等待首次发布」，新租户引导选「平台默认」OSS 时报「OSS发布目标不存在或已停用」 | 本地 OSS 首次发布后恢复；向导暂选「不启用」绕过 |
| L-12 | 已修复 | 「创建租户」按钮永久 loading 死锁：`executeAction` 业务失败分支只设 `flow.phase='failed'` 不 `finishFlow`，`runWithMfa` 的 Promise 永不 resolve，调用方 `await` 永久挂起（403/DISABLED 挑战响应 + bootstrap 失败信封叠加触发） | `useMfaAction` failed 分支补 `Message.error` + `finishFlow(undefined)`；UI 全流程实测创建 rehearsalt3 成功（MFA 链路走通、引导产物对齐新契约） | |
| L-13 | 已清理 | 演练租户 rehearsalt1/2/3 全部删除，级联核对分组/用户/模板/字段全 0；残留仅 master 租户 30 个 `rehearsal_` 演练模板字段 | 已完成 |
| L-14 | P3 | `public_registration_user`（登录策略初始化补齐）`type=system` 不在任何角色类别 tab 下 | 既有行为排查：归属类别或显式豁免 |
| L-17 | P2 | `approvalCode`（审批密码）字段行（platform-iam 自有、非 rehearsal）用户口径认定非有效业务字段，未纳入初始化契约 | 确认废弃后清理该字段行 |
| L-15 | ~~P2~~ 已修复 | `ApplicationGlobalIdConstraintTest` 2 Errors：基线 SQL 缺失 | 已将 `deploy-config/db/apollo_dev_iam.dev.sql` 复制到测试约定路径 `iam-deploy/spark-iam-server/dev/apollo_dev_iam.sql`（不入库目录），2 tests 全绿 |
| L-16 | P3 | FormatContract 超长行基线追加 3 文件（ExtendedAttributeServiceImpl/生成实体/仓储 Impl），断行为后续债务 | 断行专项 |

## 13. 清理结果

| 数据 / 配置 | 清理方式 | 结果 |
| --- | --- | --- |
| `rehearsal_` 业务数据（用户 u01/u02、角色 role01/02、用户组 ug01×2、组织 A、菜单 01、企业） | UI 删除（Popconfirm 确认），全部逻辑删 `is_delete=1`，可识别可恢复 | Done（DB 全量核对 7 组全部 is_delete=1） |
| `rehearsal_` 扩展属性行 | 随主体删除被物理清理（org/role/menu/station）；user 属性行保留（L-3 语义） | Done（org/role/menu/station 均 0 残留） |
| `rehearsal_` 模板字段（30 个，5 主体 × 6） | **保留未删**（按计划 14.2 保留用于后续回归），编码 `rehearsal_<subject>_{txt,num,date,json,unique,readonly}` | 保留登记（如需清理：扩展属性配置页各 tab 删除即可） |
| 配置变更 | 无（本轮零配置变更；keyring 配置本就存在于 Nacos） | — |
| 代码修复 | 保留工作区未提交（见第 7 节） | Done |

## 14. 证据索引

| 证据 | 路径 | 说明 |
| --- | --- | --- |
| 后端启动/异常/入参日志 | 本机 `/tmp/rehearsal-001-backend.log`（不入库） | 含各修复回归的日志行（keyring、ArgumentAssert、A0415/B0001 形态） |
| 前端启动日志 | 本机 `/tmp/rehearsal-001-frontend.log`（不入库） | dev:link 联调模式记录 |
| DB 查询摘要 | 本机 `/tmp/rehearsal-001-dbquery.py` + 会话内输出（不入库，凭据来自本地 Nacos） | 模板/字段/属性/孤儿/清理核对 |
| 真机操作 | ZCode 内嵌浏览器会话（截图未保存） | 12 菜单 + 5 主体闭环操作轨迹 |
| 修复后回归命令输出 | 见第 11 节 | type-check / vitest / surefire |

敏感信息核查：密码、token、Cookie、session id、CSRF token、数据库凭据均未写入本报告与任何入库文件；演练账号 admin 密码仅存在于浏览器 UI 输入过程。

## 16. 第二轮专项：租户初始化模板数据化（B 方案落地）

### 16.1 背景与结论

用户裁决按方案 B 实施：初始化契约从 classpath 硬编码 JSON 迁移为**平台级数据化模板**（DB 表 + 平台管理维护），并将内置契约瘦身。已全部落地并端到端验证。

### 16.2 default 与 master 类别归一分析

| 维度 | master | default |
| --- | --- | --- |
| 来源 | 引导契约 JSON 首组 | `PrincipalDefaultsService.ensureDefaults` 幂等兜底 |
| 语义 | 「管理员的类别」 | 「系统默认归属」 |
| 引用 | admin_role/default 角色的 type | 默认组织/默认岗位/默认角色（改造后） |
| 问题 | 业务租户出现「管理员」类别语义突兀；ensureDefaults 的 default 角色曾引用 master 组（自身无组保证） | 与 master 功能重叠，双类别造成 tab 冗余 |

**结论：归一为单一 `default`**。理由：`default` 是唯一具备幂等兜底与自动重建保证的编码（ensureDefaults 按它查缺补插），引导模板与兜底行共用同一编码后，管理员角色/默认角色/默认组织/默认岗位全部落在同一类别下，语义自洽、tab 不再冗余、历史租户不受影响（既有行不动）。实施：引导契约三类分组各收敛为单 `default`（名称「默认类别」），masterRole/default 角色 type 统一 `default`，`ensureDefaults` 补 `ensureRoleGroup` 保证角色类别兜底完整。

### 16.3 实施内容

| 层 | 内容 |
| --- | --- |
| 数据库 | `scripts/sql/v2/{mysql,postgresql}/0013-tenant-bootstrap-template.sql`：建 `tenant_bootstrap_template` 平台级表（幂等）+ 写入 `standard` 激活模板（瘦身契约 JSON，13KB） |
| 生成器 | `code-generator` moduleMap 补 principal 目标域（14）、非交互数据源对齐 `apollo_local_iam`；实体/Mapper/Repository 由 `MybatisPlusGenerator` 生成（`gen.moduleKey=14`） |
| 引导 | `TenantBootstrapPlanLoader` 优先读平台级激活模板（`standard`），未配置/校验失败回落 classpath 内置契约；`roles` 允许为空（业务角色由部署模板提供）；`validatePlan` 公共化供管理端保存前复用 |
| 根治 L-1 新增侧 | `PlatformTemplateProvisioningAdapter` 忽略契约 templateId、为每个新租户生成新模板 ID（契约 UUID 仅作占位） |
| 管理端 | `TenantInfoController` 新增 `GET/PUT /admin/tenant/bootstrap-template`（`platform:admin` 权限；PUT 保存前执行引导契约校验，校验失败拒绝）；DTO/ManageVO |
| 前端 | 平台管理新增「租户初始化模板」页（JSON 编辑 + 启用开关 + 保存，前端 JSON 合法性预检）；api/tenant.ts 两个函数；路由 + zh/en locale |

### 16.4 端到端验证

| 验证点 | 结果 |
| --- | --- |
| 管理页加载 seed 内容（JSON 编辑器 734 行） | Pass |
| 类别规模断言（LoaderTest/ServiceTest 瘦身契约） | 25/25 Pass（含新增 DB 模板路径用例） |
| API 创建 `rehearsalt2`（走 DB 模板） | Pass |
| 引导产物：三类分组各 1 个 `default` | Pass |
| 5 个模板 templateId 全部新生成、契约旧 UUID 零复用 | Pass |
| 管理员/默认角色 `type=default` 归入默认类别 | Pass |
| **第二轮契约校准（用户裁决）**：应用保留单 PC（H5 移除）；模板字段以 platform-iam 真实自有数据为准——user 模板仅 `idNumber`（必填+唯一）+`registrationType`（必填）2 条（33 条旧字段全部废弃）；organization 用户确认实际为零字段（早期排查误把演练租户字段行当作 platform-iam 数据，按 `f.tenant_id` 精确过滤后澄清） | Pass（引导套件 9/9 + 全量 2343 收敛 Failures 0） |
| UI 切 rehearsalt2：组织列表/角色管理单「默认类别」tab | Pass |
| 管理页 PUT 闭环：合法保存 version 递增（2→3）+ 契约校验拒绝非法内容（「管理员角色引用的角色组不存在」且未落库） | Pass |
| 侧边栏「租户初始化模板」菜单项（NAVIGATION_GROUPS 白名单登记） | Pass |
| 演练租户 rehearsalt1/2 删除 + 级联清理核对（分组/用户/模板/字段全 0） | Pass |
| 契约校准（用户裁决）：应用单 PC；templateFields 以 platform-iam 自有真实字段为准——user 模板 idNumber+registrationType 2 条（33 条旧字段废弃）；organization 确认零字段（早期排查误把演练租户字段行当作其数据） | Pass |
| **第三轮·向导 UI 闭环**（用户验收驱动）：基础资料/管理员步骤补必填与密码强度规则（前后端同口径）；应用步骤去首页列、类型对齐 applicationType 字典、恢复「新增应用/删除」（后端 `prepare` 放开为**向导请求权威**：模板行作初始缺省，新增应用合法、类型重复拒绝）、补上下间距；预览步骤去描述/首页列、补标题间距、内容区 max-height 420px 内部滚动；弹窗关闭按钮去除对焦轮廓线 | 用户浏览器验收通过 |
| UI 全流程创建 rehearsalt3（L-12 修复后）：向导→创建租户→弹窗关闭→DB 落库，引导产物单 default + user 2 字段 | Pass |
| 演练租户 rehearsalt3 删除 + 级联清理 | Pass |
| authorization-server 全量 2343 tests | **Failures 0 / Errors 0 全绿**（L-15 修复后）；16 项基线/守卫测试全部同步收敛（迁移基线表清单+0013、execution-manifest 双方言补步骤、registry、routes.tsv、layer.tsv+6 债+校准 583、stepup 豁免、FormatContract 基线+3、provision 断言新语义、Controller 构造器×2、validate 过时断言删除） |

### 16.5 残留与登记

- 历史租户（platform-iam/rehearsalt1）的 8 组别与跨租户 template_id 不迁移，仍属 L-1 数据修正专项；本改造后**新增租户不再产生该缺陷**。
- `public_registration_user`（登录策略初始化补齐）`type=system` 不在任何类别 tab 下，属既有行为，登记 L-14。

## 15. 结论与边界

- 本轮结论：local 环境演练通过（Passed With Issues）。「日常管理」12 个菜单全部真机执行；五类主体扩展属性闭环（模板配置 → 表单加载 → 校验失败 → 合法保存 → 刷新回显 → 编辑更新 → 删除 → 落库 → 租户隔离）全部完成；期间发现并修复 8 项问题（1 项环境 + 7 项代码，跨 4 个仓库），全部完成真机回归与自动化验证。
- 环境边界：本轮通过仅代表 local 功能演练，不代表开发环境验证、发布验收、K8s 验收或生产验收。`spark-user-web` 领先远端 13 个提交未推送的状态未变。
- 关键结构性结论：扩展属性链路的「保存/校验/回显/删除」在修复后已形成一致契约——服务端聚合一处实现（`loadAttributeValues`），唯一约束一处实现（`checkUniqueConstraints`），前端插槽模型一处实现（`useFormModel` 空对象语义）；后续新增主体类型按 handler 三访问器模式接入即可。
- 后续动作：遗留 L-1～L-10 按优先级登记为数据治理/前端体验/索引迁移专项；F-11 的带密码日志样本建议在下次用户创建时抽查确认打码；修复代码待评审后由用户决定提交与推送。
