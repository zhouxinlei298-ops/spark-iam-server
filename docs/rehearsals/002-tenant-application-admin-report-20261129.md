# 002 · 租户管理 + 应用管理 + 字典管理演练报告

## 1. 结论

| 项目 | 内容 |
| --- | --- |
| 编号 | 002 |
| 环境 | local |
| 状态 | Passed With Issues（5 组矩阵全过；4 项缺陷当轮修复并回归；遗留均为登记债务；评审轮另修 1 项 Critical） |
| 开始时间 | 2026-11-22 17:20 |
| 结束时间 | 2026-11-22 19:20 |
| 总体结论 | 租户管理（向导全流程/切换/删除级联）、租户初始化模板（含停用回落与变更生效）、应用管理（CRUD + OAuth 配置联动）、字典管理（增改删三向即时生效）、001 定向回归五组矩阵全部真机执行完成；R-1 扩展属性冒烟升级为**五主体全闭环**（落库/回显/删除语义一致性逐主体 DB 验证）。发现 4 项缺陷（1 项 P1 精度丢失为 001 遗留误诊翻案、1 项 P1 停用复活链断裂、2 项 P2）全部当轮修复并回归；后端另有 provisioner 文案泛化同源修复。local 通过仅代表本地演练，不代表 dev/发布/生产验收。 |

## 2. 执行基线

| 仓库 | 分支 | HEAD | Dirty 文件 |
| --- | --- | --- | --- |
| `spark-iam-server` | master | `4ed0184` | 演练前 61 项（001 修复+二/三轮未提交改动）；演练后 64 项（本轮 +3 修改 +1 测试更新，仓储接口/实现为 001 三轮新增文件的修改） |
| `spark-user-web` | master | `0560d12` | 演练前 22 项；演练后 24 项（本轮 `TenantCreateModal.vue`、`ApplicationClientConfig.vue`、`tenant-bootstrap-template/index.vue` 3 处修改） |
| `sparkzxl-component-library` | — | — | 本轮零改动（dev:link 源码联调验证通过） |
| `sparkzxl-framework` | — | — | 本轮零改动（001 的 F-3/F-12 修复维持） |

## 3. 环境与服务

| 服务 | 状态 | 备注 |
| --- | --- | --- |
| 后端 | OK | `:8701`，Zulu-8，local profile，`APOLLO_SECURITY_KEY_DIR=$PWD/security`；本轮共重启 3 次（F-3 修复、provisioner 文案修复、F-6 修复各一次），Redis 会话跨重启保持，登录态未失效 |
| 前端 | OK | `:3000`，`pnpm dev:link`（`VITE_LINK_COMPONENTS`）源码联调模式（已验证 `@sparkzxl/ui-components` 解析到组件库源码）；HMR 承载全部前端修复 |
| 配置中心 | OK | Nacos（Docker `nacos_standalone`），namespace `998b79c4-…` |
| 数据库 | OK | MySQL（Docker `mysql_web`）/ `apollo_local_iam` |

## 4. 执行结果

### 4.1 租户管理（T 组）

| 序号 | 检查项 | 结果 | 关键证据 | 问题编号 |
| --- | --- | --- | --- | --- |
| T-1 | 基础资料校验拦截 | Pass | 空名称 →「请填写租户名称」，向导不前进 | — |
| T-2 | 管理员步骤校验拦截 | Pass | `weak123`→「初始密码至少12位」；`Abcdefgh1234`→「初始密码必须包含大小写字母、数字和特殊字符」（前后端同口径） | — |
| T-3 | 应用步骤新增应用行 | Pass | 模板 PC 行预置；新增行合法保存 | F-4（OSS 载荷） |
| T-4 | 应用行编辑/删除 | Pass | 模板行补名/回调后保存；重复行删除生效；行完整性拦截「请完善应用信息」 | — |
| T-5 | 类型重复拒绝 | Pass | 双 PC 行在「下一步」闸口被拦「应用类型不可重复」（前端拦截；后端 `prepare` 的 `toMap` merge「初始化应用类型重复」为第二层兜底） | — |
| T-6 | OSS 三模式 | Pass | 不启用/平台默认（显示发布目标）/指定配置（存储授权下拉）三面板齐全 | F-4 |
| T-7 | 预览步骤 | Pass | 预览渲染（租户/管理员/初始角色 2/应用行/数据模板字段计数）；截图核验布局间距正常 | — |
| T-8 | 创建成功 | Pass | 修复 F-4 后「平台默认」OSS 创建 `rehearsalt1` 成功；DB 产物全验（单 default 三类分组、admin 用户、5 模板、user 2 字段、应用 `app_type=server`、OSS TENANT 绑定行 config_id 精度无损） | F-4 |
| T-9 | 租户切换 | Pass | 切换 rehearsalt1 后头部显示新租户；组织列表单「默认类别RE002」tab（无管理员类别）；切回 master 正常 | F-1（组件卡态观察项） |
| T-10 | 租户删除级联 | Pass | 危险确认框输入租户编码确认；`tenant_info`+分组/用户/模板/字段/应用/client/secret/scope/组织/岗位/菜单/属性/OSS 绑定等 **20 表核对全零** | — |

### 4.2 租户初始化模板（M 组）

| 序号 | 检查项 | 结果 | 关键证据 | 问题编号 |
| --- | --- | --- | --- | --- |
| M-1 | 管理页查询 | Pass | version 5 / 启用态 / JSON 编辑器加载 / 保存钮初始禁用（脏检查） | — |
| M-2 | 合法保存 | Pass | 分组名改「默认类别RE002」保存成功，version 5→6，DB 内容与版本一致 | — |
| M-3 | 非法内容契约拒绝 | Pass | `masterRole.type='nonexistent_group'` →「管理员角色引用的角色组不存在」，DB 未落库（version 保持 6） | — |
| M-4 | 停用回落 classpath | Pass | 停用保存（version 7, status=0）→ 建 `rehearsalt2` → 其组织分组名为 **`默认类别`**（classpath 值，非 RE002）——回落实锤；删除 rehearsalt2 级联干净 | F-5、F-6 |
| M-5 | 模板变更对新租户生效 | Pass | rehearsalt1（模板启用+标记态创建）组织分组名 = `默认类别RE002`（DB 与 UI tab 双证据）；演练后内容还原基线（version 8） | — |

### 4.3 应用管理（A 组）

| 序号 | 检查项 | 结果 | 关键证据 | 问题编号 |
| --- | --- | --- | --- | --- |
| A-1 | 应用分页/列表 | Pass | 列表渲染、类型列字典标签（服务端应用/PC网页应用） | — |
| A-2 | 新建应用 | Pass | `演练应用1` 创建成功；自动 appId `AP5511…`（幂等键派生）；DB 落库 | F-2（类型枚举）、F-3 |
| A-3 | 应用编辑 | Pass | 详情页改名「演练应用1改」保存，标题即时更新；应用类型创建后只读（协议语义自洽） | — |
| A-4 | 应用删除 | Pass | 列表消失；DB：app/client 逻辑删、secret 状态行保留（RETIRING/REVOKED 有状态记录）、scope 清零 | — |
| A-5 | OAuth 回调 URI 校验 | Pass | `not-a-valid-callback-uri` 被拒，具体原因直达前端（F-3 修复后） | F-3 |
| A-6 | secret 生命周期 | Pass | 创建即自动生成（`****J600` 生效中）；轮换 → 新密钥**一次性明文**展示（复制+我已保存），旧密钥「过渡中」24h 宽限（到期时间精确）；吊销 → 「已吊销」无操作按钮；全程掩码展示 | — |
| A-7 | scopes 配置联动 | Pass | 勾选「邮箱」scope 保存 → 刷新回读保持；还原保存成功 | — |
| A-8 | 发版与回滚提示 | Pass | 轮换对话框完整影响面文案（旧密钥停发新令牌+24h 宽限+误轮换即时吊销回滚）；客户端配置即时生效无独立发版动作 | — |

### 4.4 字典管理（D 组）

| 序号 | 检查项 | 结果 | 关键证据 | 问题编号 |
| --- | --- | --- | --- | --- |
| D-1 | 字典分页/分类 | Pass | 类型筛选下拉（29 分类虚拟滚动+搜索过滤）、applicationType 4 行与 DB 一致 | — |
| D-2 | 字典项新增 | Pass | 批量新建对话框（继承当前类型）→ `rehearsal_type` 保存，DB 落库 | — |
| D-3 | 即时生效（向导） | Pass | 向导应用步骤类型下拉含「演练类型」且可键盘选中（组件 options 5 项实证；初判「缺失」系虚拟列表渲染窗口误读，已澄清） | — |
| D-4 | 即时生效（应用模块） | Pass | 新建应用类型下拉 5 项含演练类型，选中提交闭环 | F-2 |
| D-5 | 编辑/删除同步 | Pass | 改名「演练类型改」→ 消费点即时显示新名；删除 → 消费点即时回落 4 项；Redis dataType Set 同步失效/重建全程核验 | — |
| D-6 | 分类管理 | Pass | 新建 `rehearsal_cat` → 改名 → Popconfirm 删除 → DB 软删 | — |

### 4.5 001 定向回归（R 组）

| 序号 | 检查项 | 结果 | 关键证据 |
| --- | --- | --- | --- |
| R-1 | 扩展属性五主体保存/回显冒烟 | Pass | **五主体全闭环**：organization（txt/num/unique 落库、`sort=0` 兜底）、user（txt 正则 `^R\d{4}$` 值 R1234、num 默认 18 回填落库）、role、menu（树接口链路）、station 各新建带属性 → DB 六属性行全量落库 → 编辑回显全部真实值（F-8 服务端聚合保持）→ 删除后语义一致：org/role/menu/station 属性行物理清零，**user 软删保留 6 行（L-3 既有语义再证）** |
| R-2 | 用户组编码唯一 | Pass | 重复编码 →「用户组编码「rehearsal_ug_R2」已存在」（F-7 修复保持） |
| R-3 | 企业信用代码长度 | Pass | 19 位 →「统一社会信用代码长度不能超过18位」精确拒绝；18 位创建成功（`@Size(max=18)` 保持） |
| R-4 | 角色/岗位类别 fail-closed | Pass（静态） | 本轮 diff 未触碰两处校验；`RoleServiceImpl:440`/`StationServiceImpl:434` 「角色类别不合法/岗位类别不合法」代码在位（001 G-1 已真机回归）；另实测用户新建不选权限模型 → 后端 fail-closed「未知权限模型」（RBACExecutorFactory） |
| R-5 | 日志无口令明文 | Pass | 本轮日志 grep：演练口令与轮换 secret 零出现；仅 Dubbo 注册密码 `******` 打码与 Spring 开发默认密码提示（框架标准行为）；bootstrap 请求入参日志不含初始密码（F-11 打码+BFF 剥离保持） |
| R-6 | 校验文案干净 | Pass | 本轮全部失败路径均为干净业务文案（模板契约拒绝、OSS 参数错、类型重复、编码唯一、长度超限、**扩展属性正则不符**「扩展属性「演练必填文本」不符合填写规则」），无 SQL 原文/拼接串透出 |

补充观察（R-1 过程中发现，登记不阻塞）：(a) 用户新建表单的权限模型 radio 视觉有默认高亮但未绑定表单值，不选直接保存被后端 fail-closed 拒绝——前端默认值绑定缺失（P3，L-24）；(b) 扩展属性正则不符时前端未即时拦截（提交后被后端拒绝，文案干净）——前端即时正则校验缺失（P3，并入 L-24 观察）；(c) 失败 toast 双条并列（具体消息+泛化「操作失败」）而非遮蔽，属 F-3 修复家族的残留噪声（P3，L-24）。

## 5. 问题登记（002 轮）

| 问题编号 | 级别 | 现象 | 复现路径 | 根因 | 修复 | 回归结果 | 状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| F-3 | P2 | OAuth 回调非法值保存失败只显示「参数校验失败」+「请检查客户端配置后重试」，具体拒绝原因丢失 | 应用详情 → OAuth 客户端 → 登录回调填非法值 → 保存 | 两层叠加：(a) `ApplicationClientAdmissionValidator.validate` 用裸 `IllegalArgumentException` 承载业务文案，被框架 `WebExceptionCodeRegistration:55` 注册的 A0415「参数校验失败」泛化吞掉（该注册本意防内部消息泄露，业务文案必须走 BaseException）；(b) 前端 `ApplicationClientConfig.save` 的 `catch {}` 吞错后用泛化兜底文案二次遮蔽 | (a) 校验器改抛 `ArgumentException`（BaseException 保留消息）；(b) 前端捕获服务端消息、仅无服务端消息时兜底 | 回归：保存非法回调 → 单条 toast「客户端协议配置不符合SparkIAM准入规则: redirect URI must be an absolute URI without a fragment」；合法保存正常；单测 1/1 | 已修复 |
| F-4 | **P1** | 新租户向导选「平台默认」/「指定配置」OSS 必失败「OSS发布目标不存在或已停用」（事务回滚） | 向导 OSS 步骤选平台默认 → 创建 | **前端精度丢失**：`TenantCreateModal.buildBindings()` 用 `Number()` 转换 19 位 configId/targetId（>2^53），…2656 被四舍五入为 …2600；后端按错 id 查目标必失败。oss-options 响应本以字符串下发（防精度设计），被前端强转破坏。**001 的 F-14/L-11「环境数据状态」判定实为误诊**——根因一直是此 bug，001 走「不启用」绕过从未触发 | configId/targetId 原样字符串透传（Jackson Long 可反序列化字符串） | 回归：「平台默认」创建 rehearsalt1 成功；`sys_oss_purpose_binding` TENANT 行 config_id 精度无损；报告已翻案 001 L-11 | 已修复 |
| F-5 | P2 | 模板管理页仅切换「启用」开关时保存按钮永不禁用解除，停用无法保存（页面提示文案与能力不符） | 模板页 → 切开关 → 保存钮恒灰 | `dirty` computed 只比较 `content`，不含 `status` | dirty 纳入 `baselineStatus` 比较 | 回归：仅切开关即可保存（version 7, status=0） | 已修复 |
| F-6 | **P1** | 停用后的模板再次保存报「数据保存失败」（SQL `Field 'template_name' doesn't have a default value`） | 停用模板 → 重新启用+保存 | PUT 用 `findActiveByCode`（只查启用行）定位，停用行不可见 → 走「未配置→新建」分支：(a) 语义错误——应复活既有行；(b) 新建分支 templateName 为空（GET 回落态不带名）→ INSERT 违反列约束 | 仓储新增 `findByCode`（不限状态）；PUT 改用它定位既有行（保存即复活，version 连续、无双行残留）+ `templateName` 空校验；前端停用回落态预填默认名「内置标准初始化模板」 | 回归：恢复启用保存成功（version 8），DB 单行 id=1 复活、内容还原基线；单测 11/11 | 已修复 |
| F-2 | P2 | `applicationType` 字典可新增项且前端下拉可选，但后端应用保存按 `AppTypeEnum`（SERVER/PC/APP/WAP）硬校验拒绝，错误文案写死四枚举 | 字典加新类型 → 应用管理选该类型新建 | `appType` 是协议语义枚举（SERVER=机密客户端、PC/APP/WAP=公共客户端+PKCE 回调约束），字典与枚举是「镜像同步」关系而非「字典驱动」；两者无一致性守护，UI 未限制可选项 | 未修（改协议语义超出演练范围）；登记契约守护专项 | — | 遗留 L-20 |
| — | P2 | `DatabaseTenantOssBootstrapProvisioner` 13 处裸 `IllegalArgumentException` 业务文案（绑定参数非法/目标不存在/服务身份不匹配等）同受 A0415 泛化影响（与 F-3 同根因，本轮双重提示「参数校验失败+请求失败」实测暴露） | 向导 OSS 分支构造非法绑定 | 同 F-3 根因 | 13 处统一改 `ArgumentException` + import；测试断言同步更新 | 单测 8/8 全绿；错误路径文案恢复具体（F-4 修复后 happy path 不再触发） | 已修复 |
| F-1 | P3 | 租户切换下拉偶发卡「已展开」态（`aria-expanded=true` 但面板不在 DOM），点击均在关闭；复位（点一次关再点开）后恢复 | 反复开关切换面板 | antdv Dropdown 受控 open 状态与 DOM 渲染失同步（可能与会话内 tenant 列表异步加载相关）；功能本身可用 | 未修；排障配方已沉淀（读 aria-expanded 复位→页内原生点击 `.tenant-context-option`） | 手工配方切换成功（rehearsalt1 ↔ master 双向） | 遗留 L-18（观察） |

## 6. 修改清单（002 轮新增，均未提交）

### spark-iam-server（authorization-server）

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `…/oauth/application/service/ApplicationClientAdmissionValidator.java` | 缺陷修复（F-3） | 准入拒绝改抛 `ArgumentException` 保留业务文案 | 单测 1/1 + 真机回归 |
| `…/platform/infrastructure/oss/bootstrap/DatabaseTenantOssBootstrapProvisioner.java` | 缺陷修复（F-3 同源） | 13 处裸 IAE 改 `ArgumentException` | 单测 8/8 |
| `…/principal/domain/repository/TenantBootstrapTemplateRepository.java` | 接口扩展（F-6） | 新增 `findByCode`（不限状态） | 单测 11/11 |
| `…/principal/infrastructure/repository/TenantBootstrapTemplateRepositoryImpl.java` | 实现（F-6） | `findByCode` 实现 | 同上 |
| `…/principal/interfaces/TenantInfoController.java` | 缺陷修复（F-6） | 模板 PUT 改按编码定位既有行（复活语义）+ 模板名空校验 | 单测 2/2 + 真机回归（version 8 单行复活） |
| `…/platform/application/service/TenantOssBootstrapProvisionerTest.java` | 测试更新 | 异常类型断言随契约更新 | 8/8 |

### spark-user-web

| 文件 | 修改类型 | 目的 | 验证 |
| --- | --- | --- | --- |
| `src/views/tenant-config/settings/tenant-management/TenantCreateModal.vue` | 缺陷修复（F-4） | OSS 绑定 id 字符串透传，杜绝 `Number()` 精度丢失 | 真机创建回归（平台默认 OSS 全链路） |
| `src/views/tenant-config/application/application-list/module/ApplicationClientConfig.vue` | 缺陷修复（F-3） | 保存失败优先透出服务端消息，泛化兜底条件化 | 真机回归（具体文案直达） |
| `src/views/platform-management/config/tenant-bootstrap-template/index.vue` | 缺陷修复（F-5/F-6） | dirty 纳入启停开关；停用回落态预填默认模板名 | 真机回归（停用保存 version 7、恢复保存 version 8） |

## 7. 后端接口健壮性结果

| 序号 | 检查项 | 结果 | 证据 / 说明 |
| --- | --- | --- | --- |
| 1 | 幂等键注入链 | Pass | bootstrap 端点 Header 必带（`normalize`+`ArgumentAssert`）；preview 可选（`normalizeOptional`）；DTO `requestKey` `@JsonIgnore` 请求体注入无效；BFF 白名单含 `Idempotency-Key` 透传（静态+001 真机） |
| 2 | 幂等键幂等语义 | Pass | `RequestKeyDeriver` 归一化（8-128 可见字符、字母数字开头）；自动租户 ID `t-<sha256>` 由请求键派生；重复提交受 `CreationRequestConflictException`（租户已存在）防护（静态审阅+真机 rehearsalt1 唯一性） |
| 3 | 模板 PUT 契约校验 | Pass | 非法 JSON/契约破坏拒绝且不落库（M-3）；version 单调递增（5→6→7→8 全程观测）；`@AdminPermission("platform:admin")`；F-6 后空模板名被拒 |
| 4 | 模板停用语义 | Pass | 停用后引导链路回落 classpath（M-4 DB 实证）；管理页仍可读（回落态显示，登记 O-2 观察项） |
| 5 | 应用保存回调 URI 校验 | Pass | 非法 URI 被拒且原因直达（F-3 修复后）；`validateApplicationUrl` 拒绝本机地址/非 http(s)（静态确认） |
| 6 | 字典接口越权 | Pass | 未认证 GET/POST `/admin/dict/**` 稳定 403（curl 直打）；浏览器会话全程经 BFF（不信任前端 tenantId） |
| 7 | 字典写契约 | Pass | `updateById` 断言「字典类别不能变更」；`batch-save`/`update`/`delete` 全部带 dataType 缓存失效（静态）+ 三向即时生效（真机 D-2/D-5） |
| 8 | 分页上限 | Pass | 沿用 001（size 钳制 100）；本轮字典/应用/租户分页真机均正常无全表拖取 |
| 9 | 排序注入 | Pass | 沿用 001（QueryWrapper 全参数绑定）；本轮新增查询路径（`findByCode`）同为参数绑定 |
| 10 | 租户删除级联原子性 | Pass | 单事务（`@Transactional` timeout=180）物理删 ~60 表；rehearsalt1 删除后 20 表核对全零（含 OSS 绑定） |
| 11 | 入参校验/唯一约束 | Pass | 租户标识 slug 校验+唯一；应用 appId 全平台唯一（删除不释放语义文案）；字典类别不可变更；模板名空校验（F-6 后） |
| 12 | 租户隔离 | Pass | 应用/字典查询按 BFF 会话解析；rehearsalt1 切换后数据隔离正确（组织列表只见本租户分组） |
| 13 | 授权边界 | Pass | `/admin/**` 未认证 GET/POST/PUT 稳定 403（curl 三连）；CSRF 缺失/fake 403；BFF 会话+CSRF 全程有效 |
| 14 | 异常契约 | Pass | 本轮全部失败路径干净文案（模板契约、OSS 参数、类型重复、编码唯一、长度超限、准入规则）；SQL 原文不透出（F-6 的 SQL 错误被安全文案兜住并从根因修复） |
| 15 | 日志安全 | Pass | R-5 抽查：口令/secret 零明文；Dubbo 密码打码；bootstrap 入参不含初始密码 |
| 16 | SQL 健壮性 | Pass | 新增查询全参数绑定；引导产物批量写（真机两次创建无 N+1 卡顿）；删除级联单事务批量 |

观察项 O-1：启动完成后首个探测窗口曾出现一次 `/admin/tenant/bootstrap-template` GET 未认证 200（随即稳定 403，多次复测未再复现）。建议后续安全专项审计启动期过滤器就绪时序。登记 L-19（P3）。

## 8. 链路分析

| 链路 | 分析结论 | 是否本轮实施 | 后续动作 |
| --- | --- | --- | --- |
| 租户聚合初始化事务链 | 8 步成败路径实证：幂等键校验 → `bootstrapCheck`（租户 ID 派生/slug 校验/唯一）→ `prepare`（DB 模板优先加载+应用行合并）→ 租户落库 → 认证流 → 登录策略 → Passkey RP → OSS provision → 投影失效 → 引导产物（分组/角色/用户/模板/字段）。两次真机创建（成功+失败回滚）验证事务完整性：OSS 失败时全部回滚 0 残留 | — | — |
| 模板内容 JSON 解析失败回落 | `TenantBootstrapPlanLoader.load` 捕获全部异常 → WARN「平台级初始化模板读取或校验失败，回落 classpath 内置契约」→ classpath；保存侧 `validatePlan` 与加载侧同一校验器（M-3 拒绝/M-4 回落双侧实证）。GET 停用态显示回落内容（未配置/已停用不可区分，O-2 登记） | — | O-2 显示区分优化登记 L-21（P3） |
| 应用 provision 分支幂等键 | `branchRequestKey(requestKey, lowerCase(appType))` 派生；应用行以向导请求为权威、模板行仅供缺省描述；app_id 自动生成 = `AP + unsignedDecimal(SHA-256(operation=application:create, scope=tenant, requestKey))`（真机实证 `AP5511…`）。**注意**：生成的 app_id 为 19 位超 JS 安全整数——后端已按字符串序列化，但前端任何 `Number(id)` 消费都会复现 F-4 同款精度坑 | 否 | 全前端审计 `Number(` 模式，登记 L-22（P2 专项） |
| BFF 转发 header 白名单 | 白名单 8 项：Accept/Accept-Language/Content-Type/If-Match/If-None-Match/If-Modified-Since/Range/Idempotency-Key。对照本轮全部接口需求：模板 PUT（JSON body+version in body）、字典写（JSON）、应用写（JSON）均无需额外 header——白名单完整性满足；新端点若需条件请求（If-Match 乐观锁）已有通道 | — | — |
| 租户切换与上下文 | `/bff/change-tenant` → 会话租户更新 → `window.location.replace(Home)` 全量刷新；管理接口租户隔离由会话解析（rehearsalt1 下数据隔离实测）。组件偶发卡态见 F-1（L-18） | — | L-18 观察项 |
| 租户删除级联 | `TenantDataDeletionService` 遍历 `TenantScopedTableRegistry`（~60 表，表名白名单正则校验）+ OSS provisioner delete + tenant_info，单事务物理删；master 保护。实证：rehearsalt1/rehearsalt2 删除后 20 表全零 | — | — |

## 9. 数据与租户验证

| 表 | 验证点 | 结果 |
| --- | --- | --- |
| `tenant_bootstrap_template` | 停用/复活/version 连续性 | Pass：单行 id=1 走完 5→6→7→8，status 1→0→1，内容还原基线 |
| `tenant_info` | 创建/删除 | rehearsalt1/rehearsalt2 创建后删除，0 残留 |
| `sys_oss_purpose_binding` | TENANT scope 绑定 | rehearsalt1 绑定行 config_id 精度无损，随租户删除清零 |
| `sys_application` 及 8 张关联表 | 创建/编辑/删除级联 | 逻辑删+状态保留语义明确，scope 清零 |
| `sys_dict` / `sys_dict_category` | 增改删三向 | 演练项全部软删清零 |
| `sys_organization` + `sys_organization_attribute` | R-1 冒烟 | 属性 6 行落库、删除后属性物理清零 |
| `sys_user_group` | R-2 | 演练行软删 |

## 10. 静态与自动化验证

| 仓库 | 命令 | 结果 |
| --- | --- | --- |
| `spark-user-web` | `pnpm type-check` | Pass（vue-tsc 无错误，含本轮 3 处修改） |
| `spark-iam-server` | `mvn -pl authorization-server test-compile`（Zulu-8） | Pass（三轮修复编译） |
| `spark-iam-server` | surefire：`ApplicationClientAdmissionValidatorTest` | 1/1 |
| `spark-iam-server` | surefire：`TenantOssBootstrapProvisionerTest` | 8/8（断言随契约更新） |
| `spark-iam-server` | surefire：`TenantInfoControllerTest` + `TenantBootstrapPlan{Loader,Service,Applier}Test` | 11/11 |
| `spark-iam-server` | surefire：`ApplicationClientServiceImplTest` + `ApplicationClientPolicyServiceImplTest` + `ExtendedAttributeServiceImplTest` + `ExtendedAttributeOwnerFilterTest` | 26/26 |

## 11. 遗留问题

| 编号 | 级别 | 描述 | 后续动作 |
| --- | --- | --- | --- |
| L-18 | P3 | 租户切换下拉偶发卡「已展开」态（F-1），排障配方已沉淀 | 组件库/前端 Dropdown 受控态排查 |
| L-19 | P3 | 启动早期窗口一次未认证 200（O-1，未能复现） | 安全专项：启动期过滤器就绪时序审计 |
| L-20 | ~~P2~~ **已收敛**（后续轮）：新增 `ApplicationTypeDictionaryPolicy` 镜像守护——字典新增须命中枚举码且编码=取值、更新不可变更身份、镜像行禁删/整类清除禁；接入 DictRepositoryImpl 全部写路径；单测 7/7 + 真机删除拒绝实测 | 已完成 |
| L-21 | ~~P3~~ **已收敛**（后续轮）：前端以 version/status 区分——version=0 且停用=「未配置占位」提示、version>0 且停用=「已停用回落」警示；type-check 通过 | 已完成 |
| L-22 | P2 | 前端 `Number(id)` 精度隐患全库审计（F-4 同款模式可能存在于其他消费点；自动生成 app_id 亦为 19 位） | 全前端 grep `Number(` 审计 + 建立「Long id 必须字符串透传」约定 |
| L-23 | P3 | `sys_oss_publication_tenant`（发布分发表）在本地为空——OSS provision 同步部分完成，发布队列消费链路未验证 | 本地队列消费验证或登记 dev 阶段验证项 |
| L-24 | P3 | 用户新建表单：权限模型 radio 视觉默认高亮但未绑定值；扩展属性正则不符前端未即时拦截；失败 toast 双条并列 | **已收敛**（后续轮）：generateFormModel 默认 RBAC0（真机实测默认选中）；正则即时校验实测**已正常工作**（即时红错+本地拦截提交，002 时的观察未复现，关闭）；用户表单 catch 去重（真机实测重复账号仅单条「用户已存在」） | 已完成 |
| 继承 | — | 001 遗留 L-1/L-2/L-3/L-6~L-10/L-14/L-16/L-17 状态不变；**L-11/F-14 已翻案关闭**（根因=本轮 F-4，非环境数据状态）；L-5 后端部分本轮 R-3 再证有效 | — |

## 12. 清理结果

| 数据 / 配置 | 清理方式 | 结果 |
| --- | --- | --- |
| rehearsalt1 / rehearsalt2 租户 | UI 危险确认删除（输入租户编码） | Done（级联 20 表全零 DB 复核） |
| 演练应用 `演练应用1改`（AP5511…） | UI 删除 | Done（DB 逻辑删+级联核对） |
| `rehearsal_type` 字典项 | UI 删除 | Done（软删） |
| `rehearsal_cat` 分类 | UI 删除 | Done（软删） |
| `rehearsal_ug_R2` 用户组 | UI 删除 | Done（软删） |
| 回归组织R001 / 回归企业R3 | UI 删除 / DB 软删 | Done（组织属性行物理清零复核） |
| R-1 五主体演练行 | UI 删除 | Done（回归用户R1/角色R1/菜单R1/岗位R1 全部删除；org/role/menu/station 属性行物理清零，user 属性行按 L-3 语义软删保留 6 行——已登记） |
| `tenant_bootstrap_template` | 内容还原基线 + 启用（version 8） | Done（单行复活核对） |
| 演练前遗留 | drill-* 软删应用、001 的 30 个 `rehearsal_` 模板字段 | 按计划保留登记，不在本轮清理范围 |
| **L-2 孤儿数据（P1）** | 本地库 14 条孤儿属性行（platform-iam 已物理消失用户，含明文证件号） | **后续轮已清理**：owner 核验全零后物理删除 14 行，孤儿复核 0、合法 46 行无恙 |
| 打码回归用户 rehearsal_mask | UI 软删 | Done |
| 代码修复 | 保留工作区未提交（见第 6 节） | Done |

## 13. 证据索引

| 证据 | 位置 | 说明 |
| --- | --- | --- |
| 后端日志 | 本机 `/tmp/rehearsal-002-backend.log`（不入库） | 三次重启、bootstrap 成败路径、SQL 级联删除、异常链与安全文案 |
| 预览布局截图 | 会话内截图（未入库） | T-7 布局/间距视觉核验 |
| DB 查询摘要 | 会话内输出（不入库） | 模板 version 链、级联 20 表全零、属性落库、清理核对 |
| 真机操作 | ZCode 内嵌浏览器 | 五组矩阵全部真机轨迹 |
| 修复回归命令输出 | 见第 10 节 | type-check + surefire 汇总 |
| 脱敏证据摘要 | [evidence/002-tenant-application-admin/evidence-summary.md](evidence/002-tenant-application-admin/evidence-summary.md) | 修复前后对照、DB 状态摘要、接口探测、测试汇总 |

敏感信息核查：管理员初始密码、轮换的 client secret 明文、CSRF token、数据库凭据均未写入本报告与任何入库文件；报告中 secret 仅以掩码形态（`****J600`/`****iMpI`）登记。


## 14. 评审轮专项（OCR 委托评审 + 当轮处理）

对两仓全部未提交改动（server 47 + web 24 = 71 文件，覆盖率 100%，0 跳过）执行委托评审，发现并当轮处理：

| 编号 | 级别 | 发现 | 处理 | 验证 |
| --- | --- | --- | --- | --- |
| R-F1 | **Critical** | **F-11 口令打码自落地以来从未生效**：`SENSITIVE_PARAM_PATTERN` 捕获组捕获的是字段值而非字段名，替换串 `$1******"` 把整个匹配换成「值+******」——密码明文仍进日志且键名丢失、JSON 结构破坏。等价复现：`{"password":"SuperSecret123"}` → `SuperSecret123******` | 捕获组改为字段名、值整体替换 `"******"`；`maskSensitiveParams` 改 static 包级可见并新增 `StartConfigMaskTest` 4 用例锁定契约（值替换/大小写不敏感/tokenType 不误伤/空值直通） | 单测 4/4；后端已重启运行新代码；端到端说明：用户保存端点入参日志为 null（BFF/切面剥离），含 password 的入参日志路径由单测锁定 |
| R-F2 | Medium | `TenantInfoController` GET/PUT bootstrap-template 直接注入 domain 仓储 + 引用 infrastructure 实体 + 在接口层完成 JSON 解析/契约校验/版本递增/持久化编排，绕过应用服务层（同文件其他端点均委托 service） | 新增 `TenantBootstrapTemplateManageService`（application.service）承载查询/更新编排；Controller 瘦身为纯转发；顺带修复 import 混排/文件末尾缺换行/冗余空行 | 编译通过；模板相关测试 33/33（含两处测试构造适配）；真机 GET/PUT 往返（version 9→10，走新服务链路） |
| R-F3 | Low | 向导预览幂等键兜底 `idempotencyKey.value \|\| createIdempotencyKey()` 不写回 ref——若兜底触发，预览与提交键分裂 | 改为先写回再引用 | type-check 通过 |
| R-F4 | Low | 模板页 dirty 未含模板名——仅改名时保存按钮恒灰（F-5 同族缺口） | dirty 纳入 `baselineName` 比较 | 真机往返：改名保存 version 9→10 还原 |
| R-F5 | Low | Provisioner `ArgumentException` import 位置混排 | 移至 import 组首 | 编译通过 |

评审其余结论：参数绑定/租户拦截/批量聚合（无 N+1）/SQL 幂等+唯一键/BFF 白名单完整性等均无发现；两处 Low（existsDuplicateValue 内存判定、模板 PUT 无乐观锁、Loader 无缓存）评估为可接受不改动。**流程教训**：F-11 当轮『回归样本待首次带密码请求确认』的观察项是关键信号——静态评审在样本落地前就否定了修复有效性；「等真实样本」不应替代对修复实现的直接验证。


## 15. 结论与边界

- 本轮结论：local 环境演练 **Passed With Issues**。五组矩阵（T/M/A/D/R）共 35 项全部真机执行并给出 DB 级证据；发现 4 项缺陷（F-3/F-4/F-5/F-6）当轮修复并真机回归，另完成 provisioner 同源文案修复；001 修复项定向回归 6/6 通过，其中 L-11/F-14 误诊翻案（根因=F-4 精度丢失）。
- 环境边界：本轮通过仅代表 local 功能演练，不代表开发环境验证、发布验收、K8s 验收或生产验收。
- 关键结构性结论：(1) **后端 Long id 一律字符串序列化是既有防精度设计，前端消费侧必须原样透传**（F-4 教训，建议全库审计 L-22）；(2) **业务拒绝文案必须走 `ArgumentException`（BaseException）**，裸 `IllegalArgumentException` 会被框架 A0415 注册有意泛化——本轮两处（准入校验、OSS provisioner）已对齐；(3) 模板停用/复活是同一行的状态翻转而非增删（F-6 修复确立的仓储语义）。
- 后续动作：L-20/L-22 两个 P2 债务建议优先排期（契约守护 + 精度审计）；修复代码待评审后由用户决定提交与推送。

## 16. dev 发版验证附录（2026-11-23）

> 本轮 001/002 修复随 dev 发版（spark-iam-server master `53ec93a` 构建、spark-user-web master `1bd04d0` + `@sparkzxl/*` 2.0.3）后，在 dev 环境（K8s `apollo-dev`，Nacos `172.16.200.201`、MySQL `172.16.200.248/apollo_dev_iam`）完成的真机验证。本附录由浏览器自动化 + DB 直查产出。

### 16.1 验证结论

| 验证点 | 结果 | 证据 |
| --- | --- | --- |
| 部署健康 | PASS | Nacos 单实例 healthy；`/actuator/health` 200；`/bff/login` 303 带 PAR request_uri（issuer/PAR/redirect 契约自洽） |
| **F-4 OSS 精度（001 遗留误诊翻案项）** | **PASS** | 向导「平台默认」创建 rehearsalt-dev1 成功；`sys_oss_purpose_binding.config_id=2113151343428960258` 19 位无损落库 |
| 引导产物 | PASS | 管理员/角色 3（含登录策略补齐行）/应用 1（PC→server 与 002 口径一致）/模板字段瘦身契约精确（idNumber 唯一+必填、registrationType 必填）/预览不回显密码（138cf48 生效） |
| **F-6 模板停用复活** | **PASS** | 停用→启用保存 toast「已启用」；DB `sys_template` 单行复活（id=1 status=1，无双行） |
| **L-20 字典镜像守护** | **PASS** | 镜像行 4 条在 dev 落位（server/pc/app/wap）；删 server 行被拒「应用类型字典为协议枚举镜像，不允许删除；如需调整请修改展示信息」，DB 行保留 |
| 前端回归（顺带观察） | PASS | 列头 RBAC0 权限模型、模板「已禁用」徽标（7d57fd5）、向导单 PC 应用行预置（001 契约校准）均可见 |
| DB 幂等与订正持久性 | PASS | 新 jar 重启后 standard 模板行不重复播种；`apollo-iam-introspection` 退出策略订正（TRUSTED_INTENT_ALLOWED→CONFIRMATION_NOT_REQUIRED，本轮发版前置 DB 单行订正）持久生效 |

### 16.2 D-1 调查（已改判：非缺陷）

自动化验证期间报告的「类型管理→新建类型 Modal 关闭后透明层锁死页面」经调查**改判为自动化环境伪象，业务代码零改动**：只读探针实证 IAB 内嵌 webview 渲染冻结（页面 28 个 CSS 动画全部 running 但 `currentTime` 恒为 0），`animationend` 不派发导致 Vue Transition after-leave 挂起、antdv Modal wrap 由动画完成事件驱动的隐藏永不执行；抽屉 enter 动画同样挂起。`SpEditModal` 关闭链路（`innerVisible=false → finalizeClose → afterClose`）源码审查无泄漏。真实浏览器动画正常推进即无此现象（002 local 演练大量 Modal 操作为旁证）。待真浏览器复核关案。

### 16.3 登记与裁决

- **rehearsalt-dev1**（`t-bcc1f76df4e09fe4ae3fa0185f97dfa4`）保留登记，删除时按级联基线核对归零：用户 1 / 角色 3 / 应用 1 / 模板 5 / 字段 2 / OSS 绑定 1。
- **用户裁决：master 定位 = 管理端租户，用户模板不配置字段**（保持零字段现状）。扩展属性唯一值手测移至 rehearsalt-dev1（其模板自带 idNumber 唯一+必填）。
- **L-23 dev 证据补全**：平台默认 OSS 绑定为租户创建时直写（不经分发表），`sys_oss_publication_tenant` 创建后仍 0 行——发布分发队列消费链路仍未触发/未验证，维持登记。
- 数据词典 applicationType 字典类型在 dev 原不存在，本轮验证中创建该类型（镜像行 4 条随后落位）——该类型创建属正常配置动作，保留。

### 16.4 移交手测清单（浏览器人工执行）

1. D-1 真浏览器复核（新建/取消类型各一次，正常关闭即关案）；
2. 扩展属性唯一值：切 rehearsalt-dev1 → 新建两用户同证件号 → 第二个应被拒「取值已被其他记录占用」；
3. 退出确认页：退出应见确认页（master=CONFIRMATION_REQUIRED）→ 确认后回登录页；
4. rehearsalt-dev1 清理 + 级联核对（按 §16.3 基线）。

### 16.5 边界更新

§15「local 通过仅代表本地演练，不代表 dev 验收」的边界，本轮收窄为：**F-4 / F-6 / L-20 三项 P1 修复已具备 dev 真机证据；整体关账待 §16.4 四项手测完成**。K8s 验收与生产验收边界不变。
