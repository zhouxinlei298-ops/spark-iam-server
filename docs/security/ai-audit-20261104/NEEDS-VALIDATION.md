# NEEDS-VALIDATION — spark-iam-server run-2

以下条目源码已定位，但缺少运行期/部署事实；**不是 confirmed 漏洞，不分配严重性**。按优先级验证。

## P0 — legacy-prefix-tenant-header-trust

**边界与结论**：sparkzxl-boot-starter 的 BootContextFilter 在 /* 上以最高优先级把 HTTP 头 tenantId 原样写入 RequestLocalContextHolder；MyBatis-Plus TenantLineInnerInterceptor 随后用该值拼 tenant_id 条件，MetaObjectHandler 在 insert 时也用它填充 tenant_id。对于未被可信边界覆盖的四个裸前缀，未认证调用者可用 tenantId: <victim> 选择任意租户，读写/删除该租户的密码策略、用户-角色关系与密钥审计记录。

**阻断事实**

- 需要至少一个裸前缀在部署中可达（与 C3 同一阻断事实）。
- 需要知道/猜测受害租户标识；租户标识是 URL slug 且出现在 /{tenant}/auth/login，通常可枚举。
- Nacos 是否覆盖 mybatis-plus.data.enable-tenant 未在仓库内证明。

**验证计划**

- 本地/隔离：隔离库准备两个租户 A/B；无凭证 POST /password-security/list 带 tenantId: B，观察是否返回 B 的行。；再用 POST /password-security/save 带 tenantId: B 写入一行测试策略，确认 B 可见；测试后清理。；禁止对共享 dev/生产执行；只在一次性测试库验证。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

## P0 — legacy-prefix-anonymous-reachability

**边界与结论**：/password-security、/user-role-relation、/social-provider-secret-audit、/openapi/sms 四个控制器提供完整 CRUD（page/list/getById/save/update/delete/import/export）与短信发送，但都不在 /admin/** 拦截器路径内；全仓无方法级授权，两个 SecurityFilterChain 也不匹配这些路径。应用层对它们没有任何认证。

**阻断事实**

- AS 端口 8701 是否被反向代理暴露这四个前缀，仓库内没有 ingress/路由清单；部署文档只说明 AS 应对内网 loopback 暴露。
- spark-iam.enabled 是否在 Nacos 为 true；为 false 时连 /admin/** 边界也不装配（更差，不是更安全）。
- 短信平台是否启用决定 /openapi/sms 是否产生真实成本。

**验证计划**

- 本地/隔离：对隔离实例无凭证、低频请求四个前缀的只读端点（page/list/getById），记录状态码；2xx 即应用层无认证。；若外部不可达，仍应按“内部横向移动/同 Pod 调用”评估；修复方向是迁移到 /admin/** 或统一认证层。
- 部署侧：检查生产反向代理/网关的路由 allowlist，确认这四个前缀是否被转发到 8701。

## P1 — datasource-config-arbitrary-jdbc

**边界与结论**：/admin/datasource-config save/update 只做 dbType 枚举、host 非空、port 范围与长度校验，host/port/databaseName 原样拼进 JDBC URL；密码明文入库。工单 QUERY_DRIVEN 的 save/update（无 step-up）会调用 DataSourceManagerFactory.getOrCreate，HikariDataSource 构造即建立连接，随后执行模板中的 preQuerySql。因此任何通过 /admin/** 边界的用户可让服务端连接任意可达 host:port，并以攻击者提供的凭据执行 SQL；databaseName 可注入 allowLoadLocalInfile/allowUrlInLocalInfile 等 JDBC 参数。

**阻断事实**

- 需要出站网络可达目标 host:port；部署网络策略未在仓库内。
- 需要有效用户令牌（与 C1 同一前提）。
- 是否已存在可用数据源/模板，或攻击者能否自行创建（当前源码允许自行创建）。

**验证计划**

- 本地/隔离：隔离环境启动一个受控 MySQL/监听器；用普通用户令牌保存 datasource 指向它，再创建模板与工单触发连接；观察监听器收到连接。；只做连接性验证，不执行破坏性 SQL；用一次性库与一次性凭据。
- 部署侧：检查生产出站网络策略与数据源账号最小权限；修复方向是 host allowlist + 私网地址拒绝 + step-up。

## P1 — work-order-prequery-unguarded

**边界与结论**：工单模板 save/update 不做 SQL 语义校验，只检查非空与 {{pre. 占位符；preQuerySql 在任何模式下（不限于 QUERY_DRIVEN）都会被 buildPreQuerySql 取出，并在工单 save/update 时通过 JdbcTemplate.query 执行。工单 save/update 没有 @SensitiveOperationGuarded，唯一受守卫的是 /executeSQLById。模板表是全局表（ignore-table），可被任一租户用户创建/覆盖，其他租户使用同一模板时会在自己的数据源上执行被篡改的前置查询。

**阻断事实**

- 需要运行期数据源与至少一个模板字段；仓库内无法观察实际执行。
- 查询结果不回显（盲注/时间型），需用 SLEEP 或错误差异验证。
- 数据库账号权限决定 LOAD_FILE/OUTFILE 等副作用是否可行。

**验证计划**

- 本地/隔离：隔离测试库：创建 STRUCTURED 模式模板，preQuerySql 设为 SELECT SLEEP(3)，保存工单，测量响应时间；确认前置查询在 save 阶段执行。；确认模板 update 可覆盖其他租户正在使用的全局模板（用两个测试租户验证）。；修复方向：模板写入与工单执行分离（模板仅平台管理员、加 step-up），前置查询改为只读且禁止多语句/危险函数，或移除 save 阶段的执行。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

## P1 — admin-missing-function-authorization

**边界与结论**：authorization-server/src/main 与 user-web-bff/src/main 中 @PreAuthorize/@Secured/@RolesAllowed/hasAuthority/hasRole/@EnableMethodSecurity 均为 0；没有 @Aspect、SecurityContextHolder 使用或权限过滤器。管理面唯一的角色类检查是 /admin/protection/reveal-audit/** 的 userType=master，以及 OSS 平台管理与两处 master 租户判断，覆盖不到绝大多数端点。第 051 期 step-up 是“新鲜度/一次性证据”控制，不是角色授权，且挑战端点本身对任意登录用户开放。

**阻断事实**

- 仓库内没有“低权限租户用户 vs 租户管理员”的角色数据与判定点，无法从源码确定产品是否本来就认为所有登录用户等价。
- 051 的 step-up 在非 master 租户当前可能 fail-closed（FACTOR_REQUIRED），会掩盖部分端点的可达性。
- 网关/WAF 是否在 /admin/** 前追加角色校验不在本仓库。

**验证计划**

- 本地/隔离：隔离环境创建只读角色用户，携带其 Bearer 调用 POST /admin/user/update 修改自身 userType/rbacData，期望 403；若 2xx 则确认垂直越权。；同一用户调用 POST /admin/application/client/update 修改 redirectUri，观察是否仅靠前端隐藏。；核对真实角色模型与前端菜单/按钮权限是否只是展示层；若后端无对应判定，记录为系统性授权缺失。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

## P1 — sensitive-operation-coverage-gap

**边界与结论**：96 个 /admin 控制器共 570 个处理方法（加上 2 个绝对路径方法为 572），只有 21 个 @SensitiveOperationGuarded，分布在 11 个控制器；551 个端点未接入 step-up。架构测试只做正向检查（标注方法必须调用守卫）与场景覆盖，不要求危险端点必须标注，也没有豁免清单。

**阻断事实**

- 端点的实际敏感度取决于产品角色模型与部署暴露面，源码无法单独定级。
- 部分未覆盖端点可能被设计为普通配置；需要产品确认分级。

**验证计划**

- 本地/隔离：用矩阵 CSV（./endpoint-stepup-matrix.csv）逐项确认前 10 个高风险未覆盖端点的业务影响。；对低权限用户 dry-run（不存在 ID/只读路径），观察是否仅靠前端隐藏。；修复方向：建立“端点 × 敏感度 × 副作用”清单，对凭据/密钥/策略/跨租户写入默认要求 step-up，并加 ArchUnit 反向门禁。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

## P2 — default-service-token

**边界与结论**：bootstrap.yml 为 interaction-completion 与 sensitive-operation context-invalidation 提供同一个默认 service-token 字面量（43 字节），并默认 enabled=true；比较是常量时间且要求 >=32 字节，所以弱点不是比较实现，而是“未设置 env 时使用公开默认值”。发布清单只明确要求生产覆盖 context-invalidation 的 token，interaction-completion 的清单段落允许“两侧均未设置”。

**阻断事实**

- 生产是否覆盖两个 env 无法从仓库确认（无 K8s/部署清单）。
- /internal/** 是否仅内网可达属于部署网络事实。
- interactionId 的熵与可见性未验证。

**验证计划**

- 本地/隔离：隔离启动且不设置 env，用默认 token 请求两个内部端点：401 表示被拒，404/202 表示默认值被接受。；修复方向：删除默认值，启动时 fail-fast（如同 security-audit ingress 的 >=32 字节构造校验），并强制两侧 env。
- 部署侧：检查生产部署清单/Nacos 是否显式覆盖两个 token；确认 /internal/** 网络策略。
