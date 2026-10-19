# ADR-0011：SparkIAM 租户能力与 Apollo 租户业务解耦

## 状态

已接受。

## 背景

P5 将 Apollo 的登录、注册、忘记密码、Consent 与 MFA 页面统一到 `/tenant/:tenant/auth/*`，并要求 tenant 必须来自可信 interaction/client。SparkIAM 已具备 `IdentityPrincipal.securityDomain`、interaction 页面解析 SPI 和 SSO 会话隔离能力，因此出现一个边界风险：如果把 Apollo 的 `tenant_login_policy`、注册策略、忘记密码策略或“记住我”业务规则下沉到 SparkIAM，通用 IAM 框架会被宿主业务腐蚀。

多租户业务归 Apollo 所有；SparkIAM 只需要理解身份所属的安全域，才能安全地隔离 SSO、撤销会话和计算协议行为。二者名字相同，但抽象层级不同。

## 决策

1. SparkIAM 中的 `securityDomain` 定义为宿主在接入边界填入的 opaque 身份隔离维度，不解释 Apollo 的商务租户实现。
2. SparkIAM 不读取、缓存或依赖 `tenant_login_policy`、Apollo 用户表、注册流程、密码重置流程或任何 Apollo 业务策略表。
3. 认证交互页面由 `AuthorizationInteractionPageResolver` SPI 生成。SparkIAM 只提供扩展点和协议状态；Apollo resolver 从可信 interaction/client 解析 tenant 并生成 allowlisted 页面 URL。
4. SparkIAM SSO 只提供四类通用能力：
   - trusted client/interaction 的页面解析 SPI；
   - host-defined security domain SSO isolation 与跨安全域拒绝；
   - host resolver 提供的 per-tenant SSO policy；
   - host 服务端验证后的 persistent session lifetime，并被部署级与租户级 hard ceiling 截断。
5. “记住我”的业务语义归 Apollo：是否展示控件、是否接受布尔意图、允许的最大时长由 `tenant_login_policy` 判定。SparkIAM 只接收已经通过服务端验证的 positive lifetime，并不知道该偏好的产品名称。
6. SparkIAM 公共 API、注释和文档必须使用 host / integrating application / persistent session lifetime 等中性术语，禁止出现 Apollo 表名或业务策略名。
7. `IdentityPrincipal.securityDomain` 与历史 `tenantId` 序列化格式不兼容。切换发布时必须显式失效既有 SparkIAM SSO session、social login ticket 以及依赖 `AuthenticatedIdentity` 序列化的宿主 BFF session；禁止通过读取旧 `tenantId` 字段实现兼容。
8. Web BFF 的 `selectedTenantId` 只是宿主产品的当前操作租户选择，不是 Token 签发身份的安全域。租户切换必须经过
   Apollo 准入策略与审计，并保持 `AuthenticatedIdentity` 及其 `securityDomain` 不变；确需改变身份安全域时重新走授权流程。

## 后果

### 正面

- SparkIAM 可继续作为独立 IAM 框架演进，不绑定 Apollo 数据模型。
- Apollo 的租户登录策略只有一处事实来源，注册、忘记密码和记住我不会被框架层复制。
- SSO 租户隔离是通用安全能力，可被其他宿主复用。
- 会话持久化的部署硬上限仍在框架层，宿主策略无法突破全局安全边界。

### 负面与权衡

- Apollo 必须实现并维护 resolver、policy adapter 与页面 URL allowlist，宿主接入成本略高。
- “tenant”在两个层级的含义需要持续通过文档和评审澄清，不能只看字段名。
- 存量 Redis 会话必须一次性失效，用户需要重新认证；这是避免框架继续理解 Apollo 租户字段的代价。
- 如果未来多个宿主需要通用的 remember-me 表达，SparkIAM 仍应命名 persistent session lifetime，而不是复用宿主业务词。

## 备选方案

- **让 SparkIAM 直接读取 `tenant_login_policy`**：拒绝。框架将获得 Apollo 数据库和业务规则依赖，无法独立发布或复用。
- **把 tenant 从 SparkIAM 中移除**：拒绝。SSO 会话、撤销、事件和 token claim 需要安全域隔离；缺少 tenant 会导致跨租户 Cookie 复用风险。
- **在 SparkIAM 中增加 remember-me 配置**：拒绝。业务意图与允许时长归宿主策略；框架只应接受验证后的 positive session lifetime 并执行硬上限。

## 关联

- [ADR-0003：SSO 与 BFF 会话分离](0003-separate-sso-and-bff-sessions.md)
- [ADR-0009：IAM 运行时持久化边界](0009-iam-persistence-boundaries.md)
- [自助注册与租户认证流程设计](../../../architecture/self-service-registration.md)
- [应用能力管理与授权服务器扩展实施方案](../../../implementation-plans/009-application-capability-management-execution-plan.md)
