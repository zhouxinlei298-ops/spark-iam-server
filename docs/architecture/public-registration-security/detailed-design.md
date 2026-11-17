# 公开注册与密码重置安全详细设计

## 当前实施约束（2026-10-19 修订）

保留七类 SecurityKeyPurpose，不新增根密钥、派生子密钥或用途。动作凭证确定采用 32 字节随机 opaque 值，Redis 仅保存其 SHA-256 摘要与动作、序号和绑定；不采用 MAC 票据。验证码通过既有公开 VerificationSecretCipher 的 VERIFICATION_SECRET_ENCRYPTION 用途保护，并将完整流程绑定装入加密明文，在解密后复核，防止跨记录替换。

含密码幂等比较使用独立随机盐的 PBKDF2-HMAC-SHA256 校验值（初始 600000 次、32 字节盐、32 字节输出，实施时本地基准验证并限制并发）；输入为长度前缀编码的租户、用途、流程、规范化业务字段及完整 UTF-8 密码，再转规范 Base64 ASCII 作为 Java PBEKeySpec 字符输入。不使用 BCrypt 做完整请求比较，避免其 72 字节截断语义。数据库保存盐、算法版本及校验值，短期保留并清除；其剩余离线猜测风险按密码验证器处理，不能宣称等同于独立服务端秘密保护。高熵票据、Cookie 与 CSRF 可保存普通摘要；低熵账号标识的摘要仅用于关联，不宣称隐匿性。

管理 SDK 签名、BFF 租户签名迁移、OAuth/OIDC、Apollo SDK、网关和 spark-signature 均不在范围内。此处锁定可本地实施的密码与状态契约；环境来源、供应商、阈值和撤销窗口尚未验收，入口不能据此宣称公网可用。旧 MAC 向量已撤回，只作历史参考，不参与当前验收。



日期：2026-10-19。状态：设计提议，未实施、未运行验收。关联 [实施计划 047](../../implementation-plans/047-public-registration-security-plan-20261019.md) 与 [ADR/图册导航](README.md)。本文对总计划中“建议 bootstrap”和“独立验证动作”作具体化：复用 start 初始化，complete 原子校验验证码，不新增 bootstrap/verify 路径。

## D1 现状、归属与执行边界

源码核对基线：spark-user-web / 341f9ae；spark-iam-server master / 7940abd（文档工作区非干净）。前端目录实际为 spark-user-web。当前事实是静态核对，不是运行安全链验收。

| 落点 | 当前职责 | 本次修改边界 |
| --- | --- | --- |
| principal/interfaces/http/PublicRegistrationController | policy/start/verification-code/complete 与 password-reset 对应操作 | 严格 HTTP 契约、匿名安全检查、恢复端点；不签发身份令牌 |
| principal/application/service/PublicRegistrationApplicationService | 策略、限流、账号流程编排 | 统一 start、挑战接收、动作票据、业务状态编排，不另拆 registration 子领域 |
| 同层 PublicRegistrationStateStore | Redis 状态/发码/消费 | 同槽键、原子迁移、累计失败、固定截止与 PROCESSING；如需适配迁移，仍在现有分层 |
| 同层 PublicAccountRequestRateLimiter | Redis 计数 | 账号/IP/流程/租户/全局独立预算 |
| 同层 PublicSelfRegistrationUserService | 用户创建/密码更新 | 本地事务、幂等与最小角色守卫 |
| 同层 PublicRegistrationVerificationDelivery / PublicRegistrationAuditPublisher | 投递/审计 | 有界投递与独立事件，不扩展通用消息平台 |
| principal/infrastructure/adapter/PublicAccountClientAddressResolver | 来源解析 | 受信代理判断与直连保护，不信任 caller tenant/user |
| security-crypto 既有 api 与 registry | 用途化密钥与密码原语 | 扩展用途登记和受控 API，不引入用户/租户/流程模型 |
| spark-user-web 的 register、forgot-password 页面，api/public-auth.ts、components/http-client.ts | 公开流程/请求 | 专属匿名请求契约，不复用管理 BFF CSRF 或改写其规则 |

上述 principal 均指 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal`。无新增子领域、顶层业务包、Maven 模块；不修改 issuer、OAuth/OIDC、BFF、Apollo SDK 或 spark-signature。前端文件仅列计划，不在本轮修改。

输入可信度：浏览器字段、Origin 和转发头均不作为身份；路径租户须解析为启用租户，并与流程比较。接口层建立/清理现有 RequestContextScope，异常/线程复用测试覆盖清理；禁止只在 happy path 清理。未知/禁用租户策略统一最小响应，policy 也限流且不泄露内部角色与供应商材料。

## D2 接口契约与匿名会话

后端真实前缀 `/{tenant}/registration`；浏览器仍经同源 `/api` 薄代理，由代理剥离 /api。以下为拟定新契约，未发布；沿用现有响应信封风格，增加字段须同步 DTO/路由测试。

- Cookie：HTTPS 部署使用 `__Host-public-account`，32 随机字节 base64url，无填充，Secure/HttpOnly/SameSite=Lax/Path=/，不设 Domain；`spark.iam.deployment.browser-origin` 是 HTTP/HTTPS 判定来源，纯 HTTP 内网使用 `public-account` 且不带 Secure。服务端只留摘要。缺失或未知 Cookie 仅可在 start 创建，普通动作拒绝。有效 Cookie 多标签页共享，不每次 start 轮换；每流程独立 CSRF/票据。Cookie 短期寿命建议 30 分钟，流程仍固定 10 分钟；会话过期只允许重新开始。
- 头：`X-Public-Account-CSRF`、`X-Public-Account-Ticket`，各恰好一份；不复用管理 `X-CSRF-Token`。CSRF 为每流程 32 随机字节，仅摘要入 Redis。POST 精确允许 Origin＋JSON；Fetch Metadata 存在时拒绝 cross-site，缺失时仍须 Origin/CSRF，不以缺失该浏览器头单独放行。
- start 是唯一无动作票据/CSRF 的写入口：精确来源、JSON、边缘/应用初始化预算、会话总量限制；它只创建匿名状态，不发码、不创建账号。防脚本依赖后续挑战与预算，不把 Origin 当机器人认证。

| 操作 | 请求白名单（除头/Cookie） | 前置与结果 |
| --- | --- | --- |
| GET /policy | 无请求体 | 有界只读；只公开方法、条款、密码提示等必要策略 |
| POST /start | method | 固定 REGISTRATION；返回 flowId（兼容字段 registrationId）、csrfToken、expiresAt、nextAction、actionTicket、协议版本 |
| POST /password-reset/start | identifier | 固定 PASSWORD_RESET/EMAIL；规范化并绑定账号摘要，不公开账号是否存在；返回 resetId 和同结构字段 |
| POST /verification-code | registrationId、identifier、challengeResponse | CREATED 首次绑定账号；挑战+预算后预留发送，返回统一投递响应和后继票据 |
| POST /password-reset/verification-code | resetId、identifier、challengeResponse | 同上，必须与 start 绑定标识一致；不存在账号也返回同形响应 |
| POST /complete | registrationId、identifier、verificationCode（邮箱方式）、password、termsVersion、termsAccepted | 邮箱方式 CODE_SENT；密码方式初始 nextAction=COMPLETE，不需要挑战供应商；原子绑定/占位后执行业务，不自动登录。注册重名返回明确“用户名已存在” |
| POST /password-reset/complete | resetId、identifier、verificationCode、password | CODE_SENT；原子验证后重置及撤销，不接受条款/角色等额外字段 |
| POST /recover（拟新增） | flowId、purpose | Cookie/CSRF/来源必须有效；不要求未过期动作票据。受独立预算约束，原子换发后继票据/最小处理状态，无邮件或账号变更 |

同 purpose 的 identifier 绑定后不可替换；EMAIL 大小写规范化须与现有账号索引一致，禁止无条件改写邮箱 local-part。PASSWORD 用户名规范化与数据库 collation 一致。恢复凭证泄露仍受 Cookie 绑定，不能只靠 flowId 恢复。并发初始化的无 Cookie 请求可能产生多个匿名会话，受总量限制；前端初始化单飞，Cookie 被覆盖的流程失败关闭并提示重启，不使用 localStorage 协调秘密。

响应建议字段：code、message、flowId、state、nextAction、actionTicket、ticketExpiresAt、retryAfterSeconds；仅 start 返回 csrfToken。已有 registrationId/resetId 暂与 flowId 同值，禁止接受二者冲突。COMPLETED 不返回新票据、用户 ID、Token 或账号存在性信息。PROCESSING 仅返回建议重试时间。

| HTTP | 外部分类 | 使用规则 |
| --- | --- | --- |
| 200/201 | ACCEPTED / COMPLETED | 投递统一文案，完成不自动登录 |
| 400 | INVALID_REQUEST | 格式、未知/重复字段，不回显输入 |
| 403 | FLOW_REJECTED | 来源、CSRF、绑定、用途、凭证、策略拒绝，公开不细分敏感原因 |
| 409 | FLOW_CHANGED / PROCESSING | 并发状态已变或处理中，走 recover；不直接重放副作用 |
| 410 | FLOW_EXPIRED | 硬截止/终态失效，重新开始 |
| 429 | RATE_LIMITED | Retry-After；不能透露账号专属精细计数 |
| 503 | TEMPORARILY_UNAVAILABLE | 核心依赖不可用；无账号变更放行 |

验证码错误可返回统一校验失败与后继票据，但不得暴露账号是否存在；前端不依据邮箱投递结果判断存在性。不存在账号的重置采用同预算/挑战/流程，但永不创建账号，完成返回统一失败或完成语义需在产品接受枚举风险后锁定；建议完成统一“若信息有效，重置已处理”，错误验证码仍按同样预算处理。不存在账号流程仍生成随机验证码摘要但不投递，避免零验证码特殊旁路。

重置恢复渠道必须来自后端既有已验证联系方式，不得把 caller 提供的任意邮箱设为投递目标。初始化/首次投递解析账号内部 ID 并固定内部 subjectRef（不存在账号则等形空引用）；发码与完成复核该账号仍绑定同一已验证渠道，渠道/账号状态变更则作废流程，不能在 complete 按同名邮箱重新选择另一个账号。此内部引用不返回浏览器、不进入动作票据。

## D3 状态与动作顺序

状态：CREATED、DISPATCHING、CODE_SENT、PROCESSING、COMPLETED、LOCKED、EXPIRED、CANCELLED。CHALLENGE_PASSED/VERIFIED 作为一次原子动作内的逻辑检查点，不暴露可重用授权状态，修订总计划中的概念状态。

| 动作 | 状态/票据 action | 原子成功迁移 | 失败及恢复 |
| --- | --- | --- | --- |
| start | 无 | CREATED，seq=0，固定 hardExpiresAt | 不创建用户/发送邮件 |
| 首发/重发 | CREATED 或 CODE_SENT；SEND_CODE | 校验绑定、挑战接收证据、预算预留后，旧码失效，DISPATCHING；记录 deliveryId、sendCount、cooldown | 不清累计错误；超时用 recover 查看；不能重复同 deliveryId 投递 |
| 投递确认 | DISPATCHING；内部可信调用 | 成功或可模糊处理时 CODE_SENT；码已在发送前加密入库 | 明确未发送可受控返回可重发状态；未知结果不自动再发送，冷却后新投递 ID |
| 邮箱完成 | CODE_SENT；COMPLETE | 比较用途/绑定/seq/码摘要；正确则消费并 PROCESSING，记录 executionVersion/requestFingerprint | 错码累计 attempts，消费票据并 seq+1，预算内签发新 COMPLETE；达阈值 LOCKED |
| 纯密码完成 | CREATED；COMPLETE | 策略/预算核对后原子绑定用户名并进入 PROCESSING | 缺流程/票据不得直接创建用户；密码方式不读取验证码键 |
| DB 结果确认 | PROCESSING；内部 | COMPLETED，最小结果缓存 | Redis 更新失败，以 DB 记录恢复 |
| recover | 非终止状态；CSRF | 有界 seq+1，使旧票据失效；返回当前所需 action | PROCESSING 查 DB，不能再次验码/改密；过期流程禁止新业务动作 |

所有迁移先比较 tenant/purpose/method/browser/identifier、硬截止、seq/凭证摘要 和所需 action；不匹配不消耗正确流程验证码预算，另记来源滥用预算。凭证格式或摘要非法不换发票据。合法票据对应的错误业务输入消耗当前动作，返回后继票据；客户端丢响应则 recover。recover 与业务并发按同槽序号原子竞争，只有一个生效。

## D4 opaque 凭证与秘密保护契约

动作凭证为 SecureRandom 生成的 32 字节，无填充 base64url 编码，固定 43 ASCII 字符。拒绝错误长度、非规范字符/编码；不解析浏览器提供的绑定或动作。Redis 保存 SHA-256(ticket)、动作、sequence、ticketExpiresAt；全部业务绑定仅从权威状态读取。有效期最多 120 秒且不超过 hardExpiresAt。任何消费/恢复均原子替换摘要与序号，旧凭证立即失效；未通过绑定检查不得消耗合法流程的错误预算。服务端重启不重置序号或预算。

匿名 Cookie 与 CSRF 各自生成独立 32 字节随机值，仅存摘要。动作、Cookie、CSRF 相互不可替代；不得在日志、URL、持久浏览器存储或审计中记录原文。票据随机性不能证明身份或真人，必须叠加挑战和预算。

验证码不是普通 SHA-256 摘要：六位空间可被离线枚举。通过 security-crypto/api/VerificationSecretCipher 加密完整规范明文（schema、tenant、purpose、method、flowId、identifierDigest、code），存 k1 AES-GCM envelope；AAD 由公开 API 管理。解密后逐项复核上述绑定，恒定时间比较码；Lua 以刚读取的完整 envelope/状态执行 CAS，遇并发变更重新读取并有界重试，不用随机化密文作验证码相等性判据。解密、keyId 或版本不可用一律拒绝，不回退裸摘要。旧加密版本读期限覆盖在途流程硬截止，紧急撤销作废受影响流程。

账号关联摘要可用 SHA-256(长度前缀 tenant/method/canonicalIdentifier)，明确其对低熵邮箱不具保密性；Redis 读权限仍属敏感数据权限。密码幂等比较采用本页顶部固定的带盐慢速校验算法，数据库唯一记录在同事务固定首个盐/校验值；重试对相同编码重算并恒定时间比较。随机盐不是受管密钥，不建立新 keyring 或派生密钥。比较前必须完成来源、Cookie/CSRF、流程绑定及预算检查。

旧 vectors/public-account-action-v1.json 与 verify_vectors.py 属已撤回 MAC 提议，禁止作为当前契约测试。当前测试应覆盖随机凭证规范编码/摘要、状态原子消费、加密绑定替换及慢速比较的完整密码差异。

## D5 Redis 与预算原子契约

单流程建议一个 Hash：`iam:public-account:{<flowId>}:state`，无需拼入 caller 原文。字段：schemaVersion、tenant、purpose、method、browserDigest、subjectRef（仅重置内部引用）、csrfDigest、identifierDigest、state、seq、ticketDigest、policyVersion、createdAt、hardExpiresAt、codeEnvelope、attempts、sendCount、cooldownUntil、deliveryId、executionVersion、requestVerifierVersion、resultRef。不存原始账号、密码或明文验证码；投递需要的地址只在受控请求内存或既有受保护投递设施中短期持有。

Lua 输入为服务端完成格式/外部证明校验后的可信参数，但仍比较权威状态各绑定。时间由统一时钟提供并监控漂移；TTL 按固定硬截止计算，不用每次 now+10min。完成结果保留 24 小时（建议值），业务许可仍受 hardExpiresAt，过期后只可查最小结果。恢复操作不能延长业务有效期。

| 脚本/操作 | 条件与写入 | 内部返回码 |
| --- | --- | --- |
| INIT | 高熵 ID 不存在才建立，固定时间与绑定 | CREATED / EXISTS |
| RESERVE_SEND | 比较全部绑定、seq、状态、冷却、sendCount；原子废旧码并写新摘要、DISPATCHING 和 deliveryId | OK / STALE / REJECTED / COOLDOWN / LOCKED |
| CONFIRM_SEND | deliveryId 与状态匹配才更新，不重新发送 | OK / STALE |
| CLAIM_COMPLETE | 比较全部绑定与已解密复核的 envelope 快照；错码累计并推进 seq，成功原子 PROCESSING | CLAIMED / INVALID_CODE_NEXT / LOCKED / STALE / REJECTED |
| RECOVER_ROTATE | CSRF/绑定有效，推进 seq；PROCESSING 只查询结果，不换发写许可 | NEXT / PROCESSING / COMPLETED / EXPIRED |
| MARK_COMPLETE | 当前 executionVersion 与 DB 结果相符，写最小结果 | OK / STALE |

预算按单维度原子 INCR+TTL/令牌预留，按固定顺序全局→租户→IP→账号→流程执行，部分预留失败保守耗预算，不宣称多维跨槽原子。每次请求只有完成预算预留才能开始对应副作用。账号/全局维度不使用 flow hash tag；避免热租户预算变单点，压力测试后才能冻结阈值。

## D6 数据库事务、恢复与撤销

建议表名 `sys_public_account_operation`，由 principal 既有基础设施持久化归属管理，不新增领域。字段级逻辑设计：id bigint PK；tenant_id varchar(64)、purpose varchar(32)、flow_id char(36) NOT NULL；UNIQUE(tenant_id,purpose,flow_id)；status varchar(16)；execution_version bigint；lease_until datetime(3)；request_verifier varbinary(32)、verifier_salt varbinary(32)、verifier_version varchar(32)；subject_id 使用现有用户主键同型；result_code varchar(32)、created_at/updated_at/expires_at datetime(3)。不存密码、验证码、票据或原始邮箱。索引 (status,lease_until)、(expires_at)。完整 SQL 在实施时核对真实用户表、租户类型及迁移编号后编写，不在设计阶段伪造可执行迁移。

执行步骤：
1. 接口廉价校验与绑定后，PROCESSING/COMPLETED 先走同指纹恢复分支，不要求再次消费原挑战/验证码；未提交的新动作才执行预算→挑战（适用）→密码策略检查→Lua 领取 PROCESSING。未领取禁止写数据库。
2. 建立/读取唯一操作记录并比较固定版本请求指纹；已有成功直接返回最小稳定结果。不同指纹拒绝；新执行者 CAS 获取 DB lease/version。
3. 有界计算密码哈希；使用同一数据库/TransactionManager 开启本地事务锁定操作记录（通过真实 Spring 代理调用，禁止自调用导致事务失效），复核 executionVersion 与租约、策略及账号状态，依赖数据库唯一约束创建用户或更新凭据。
4. 同事务写结果；重置同事务变更凭据版本并写入既有可靠事件/outbox 能力。若没有可复用可靠能力，仅在 principal 现有基础设施补齐本用例的可靠记录，不新建消息领域。
5. 提交后更新 Redis；失败由 recover 或有界后台恢复核对 DB。禁止从 Redis 丢失推断“DB 未提交”。

DB 暂无操作记录但 Redis 已 PROCESSING：带原始同指纹请求受控重试，经 DB 唯一记录和 fencing 执行；recover 本身无密码，不代为改密。死进程恢复只能通过持有 Cookie/CSRF 的匹配请求，超期则失败关闭；后台只修复结果不保存密码重试。租约续期需版本 CAS；旧工作者在事务内发现版本改变立即退出。

凭据版本必须由实际认证/刷新路径检查或通过受保证的撤销机制生效，不能仅增加字段。COMPLETED 对外成功语义需保证旧凭据不能再获得新会话/刷新凭据；已签发离线 access token 的立即失效不是天然具备能力，必须明确有效期/在线检查与产品接受的最长暴露窗口。未冻结此决策前不得标记密码重置达到全量撤销保证。

## D7 防御执行顺序、配置与运营

请求顺序：边缘连接/体积预算→受信 peer/规范路径→方法/Content-Type/正文上限→Origin/Fetch Metadata→严格 DTO→路径租户策略→Cookie/CSRF→票据格式/摘要→权威流程绑定→动作预算→挑战/投递预留（适用）→原子状态迁移→有界密码哈希→DB 事务→审计/结果。start 在凭证步骤走唯一初始化特例，recover 不验旧票据但仍验绑定与预算。任何拒绝不继续后续昂贵动作。

配置建议归入现有宿主配置体系下的公开账号配置，名称在实现时依既有前缀确定：enabledTenants、allowedOrigins、trustedProxyCidrs、flowTtl、ticketTtl、sessionTtl、maxBodyBytes、各预算、challenge.provider/hostname/action/timeout、投递额度/队列、密码哈希并发上限、operationRetention、leaseDuration。密钥仅引用 registry，不另存材料。正式 origin/代理/供应商/配额/角色未配置时入口保持关闭；开发测试放行只在测试构件，不提供生产 bypass=true。

公开错误模糊化，内部审计记录动作/随机关联 ID/分类/脱敏来源；禁止请求体、Cookie、完整邮箱、票据、密码、验证码进入日志/APM。对挑战通过率、发送成本、队列、创建量、重放、恢复失败、数据库/Redis错误和撤销延迟设置阈值与暂停入口手册。

## D8 文件级步骤与可追溯验收

| 顺序 | 现有落点/必要新增 | 完成条件 |
| --- | --- | --- |
| 1 / R0 | Controller/DTO/路由测试及本设计 | 字段与兼容规则冻结，确认现有匿名安全链，不扩大 Bearer 豁免 |
| 2 / R1 | 既有 security-crypto/api 复用测试；principal 现有 application/service 的票据协作类（必要时新增） | opaque 规范编码、加密绑定与撤销失败关闭；无新领域包 |
| 3 / R1 | PublicRegistrationStateStore、用途/状态模型、Redis 测试 | D3/D5 每个条件迁移与 Cluster 实测 |
| 4 / R2 | 限流/来源解析、HTTP 适配与挑战/投递端口 | 廉价拒绝先行，直连/伪造头/预算和供应商故障测试 |
| 5 / R3 | PublicRegistrationApplicationService、PublicSelfRegistrationUserService、principal 既有 repository/mapper 落点的操作记录与增量迁移 | 真实 DB 唯一性、事务与版本隔离；无直接 complete 旁路 |
| 6 / R3 | 既有凭据撤销契约/可靠事件适配 | 撤销时效定义与证据；不得越界读取 IAM 内部 Store |
| 7 / R4 | register/index.vue、forgot-password/index.vue、api/public-auth.ts、公开 HTTP 请求适配 | 类型/构建、丢包/过期/多标签页/敏感数据清理 |
| 8 / R5 | 现有测试目录下单元/真实 Redis/DB/HTTP/浏览器测试及证据文档 | 下表全覆盖，注明未验证部分 |
| 9 / R6 | 授权环境的代理/配置/迁移/关闭手册 | 负责人确认、配置读回和关闭演练；不自动部署 |

新增类必须放现有领域分层并优先复用端口；注释写明安全不变量、失败/副作用，不复制代码做空泛注释。保持 Java 8、现有格式化与唯一生产注入构造器；不为测试增加注入歧义。

| 测试编号 | 威胁/设计 | 必须证据 |
| --- | --- | --- |
| T01 | 领域边界 / D1 | 无新增子领域、无跨领域内部持久化引用、OAuth/BFF 回归 |
| T02 | 伪造 / D2/D4 | 凭证逐字节篡改、长度/编码错误、非规范编码、环境混用、过期未来时间 |
| T03 | CSRF/绑定 / D2 | 缺Cookie/CSRF、跨站/同站异源、切换租户/账号、上下文清理 |
| T04 | 纯密码旁路 / D3 | 无 flow/挑战 complete 拒绝，邮件方式不能绕过所有权证明 |
| T05 | 重放 / D3/D5 | 同票据64并发一次迁移、错码后继票据、recover竞争、重发不清错误/续硬TTL |
| T06 | 并发事务 / D6 | 同账号并发唯一、同flow同指纹稳定、不同指纹拒绝、旧执行者fencing |
| T07 | 崩溃恢复 / D6 | Redis领取后、DB提交前后、提交结果丢失、进程重启；不重复改密 |
| T08 | 滥用 / D7 | 换IP同账号、同IP多账号、挑战重放、投递未知/重复、总量和成本上限 |
| T09 | 代理/协议 / D2/D7 | 伪造头、直连、超大体、重复键/头、编码路径、返回格式 |
| T10 | 故障/权限 / D6/D7 | 密钥/Redis/DB/供应商超时，审批不可登录、注册角色不可提权、撤销时效 |
| T11 | 页面/切换 / D8 | CSP/防嵌入、敏感数据不落盘、旧流程拒绝、暂停入口不影响登录 |

实施前必定：域名/代理拓扑、挑战合规与无障碍渠道、实际密码算法、账号规范化/唯一索引、纯用户名公网策略、存在性泄露可接受范围、撤销暴露窗口、预算与owner。没有这些环境输入可验证纯内核，但不能宣称全部设计已冻结或公网就绪。

## 当前实现边界（2026-10-19）

已实现：既有状态存储的用途/方式前置校验、验证码用途加密与 envelope CAS、重发保留错误次数与剩余 TTL、Cluster 同槽键；关闭无流程的纯密码注册旁路。opaque 凭证已接入浏览器绑定、独立 CSRF、单次动作和证明恢复；慢速请求比较尚未接入数据库操作记录。

当前消费仍删除流程后调用业务，因此尚无 PROCESSING/COMPLETED 恢复与同事务操作记录；不能把本批 Lua 防重放等同于数据库幂等。匿名 Cookie/CSRF、精确 Origin、严格 JSON、多维基础预算与前端联动已有本地实现。重置已固定内部 subject 和渠道摘要，但恢复用途的受控明文读取适配尚未完成，生产端口默认返回不可用，禁止从 sys_users.email 投影回退；挑战供应商也未选定，真实投递关闭。纯密码注册保持关闭，不可发布本阶段为完整功能。

改密采用显式 tenant/id/version、已验证/启用状态与持久化渠道快照的条件更新。MyBatis 通过 JDBC 产品元数据选择 mysql/postgresql 语句；严格字节比较仅在基础设施方言中实现。此处用户 version 是用户行的乐观版本，不是流程 executionVersion，不能替代操作记录 fencing。PostgreSQL 仅有本次恢复 SQL 的隔离验证，不宣称宿主全量兼容。详见 [恢复渠道与双数据库契约](recovery-database-contract.md)。

## 注册 PROCESSING 接入进展（2026-10-19）

注册 complete 在浏览器证明和预算校验后，验证码校验成功时以同槽 Lua CAS 原子删除验证码并保留 PROCESSING 快照。快照固定随机盐、PBKDF2 算法版本、完整请求比较值和原硬截止；不保存密码或验证码明文。当前比较输入顺序为流程 ID、租户、用途、方式、标识摘要、主体 ID、主体版本、渠道摘要、验证码，再附注册密码、条款版本、接受条款的规范真值、策略解析用户类型及审批要求。可空内部绑定采用固定字符串编码，各字段使用既有长度前缀编码；前端字段不能覆盖这些内部绑定。

同流程重试只使用固定盐比较完整请求，不再消费验证码；密码、条款或权限输入发生变化时拒绝。PROCESSING 禁止发码与恢复 SEND_CODE，只允许受保护 COMPLETE 重试。慢速比较后再次 CAS 流程快照，流程过期或并发票据变化不能用旧快照获得权限。

注册创建由操作记录持锁事务调用现有自助注册服务的 Spring 事务代理，用户写入、角色关系、条款同意与最小结果须同库提交；任何 false 写入结果按异常回滚。已完成记录直接返回最小结果，不再执行创建，也不因账号已存在而拒绝合法重试。数据库的首次绑定不得被 Redis 后续状态覆盖。

恢复入口先通过浏览器 Cookie、CSRF 和独立预算，仅查询可信租户/用途/流程对应的数据库结果。已提交时返回 ACTIVE/LOGIN 或 PENDING_APPROVAL/WAIT_FOR_APPROVAL，不包含主体 ID、请求证明或写入票据；未提交时只交付恢复后的动作证明。前端在下一次显式完成动作先恢复，得到终态便展示结果，不重新发送密码；不自动重试写请求。

这是注册链路的局部实现。密码重置仍使用旧验证码消费路径，完整 Redis COMPLETED 投影、撤销 outbox、受控恢复渠道适配与保留清理仍未完成。真实挑战/投递持续关闭；未宣称完整公网启用或目标环境验收。

### 操作记录字段语义

数据库表及字段注释保持简短，详细约束以本节为准。`purpose` 仅允许 registration/password-reset；`status` 为 PENDING/COMPLETED；`result_code` 为 ACTIVE/PENDING_APPROVAL/PASSWORD_RESET。`tenant_id + purpose + flow_id` 为联合主键。`execution_version` 只在数据库行锁及当前事务内有效。`subject_id` 在完成前为空，完成后记录内部用户 ID。

`verifier_version` 为固定请求校验算法版本，未知版本拒绝；`verifier_salt` 与 `request_verifier` 分别保存 32 字节随机盐、慢速请求比较值的 Base64，按敏感验证材料保护，禁止普通日志记录。记录不含密码、验证码或浏览器票据明文。`created_at`、`updated_at`、`hard_expires_at` 均为 UTC Unix 毫秒，硬截止不可因重试延长。

## 密码重置可靠撤销待办基础（2026-10-19）

既有 `PasswordResetSecurityService` 同步调用外部 SSO/授权存储及本地受信设备仓储，无法把这些外部副作用纳入密码行更新的本地事务，也没有持久化的崩溃重试证据。当前不把“密码更新后调用该服务”视为可靠撤销。

新增 principal 所有的 `PublicPasswordResetRevocationOutbox` 端口及 MyBatis-Plus 实现。追加要求已存在可写业务事务，不另开事务；待办以 tenant_id/flow_id 为联合键，固定 subject_id 与此次改密后的 credential_version，重复键引发失败并回滚本次改密，不覆盖已有意图。表和字段采用双方言简短注释。

当前字段 `status` 只写入 PENDING，`created_at` 为 UTC Unix 毫秒。该版本指向用户行本次更新后的 version，是关联此次改密的事实，尚未成为认证运行时独立校验的凭据世代号。待办不保存用户名、密码、验证码、渠道或浏览器证明。不因浏览器流程超时自动清理未执行意图。

该基础已接入公开 resetComplete 的 PROCESSING 与只读恢复，不触发任何外部凭据撤销。后续必须补齐真实适配的幂等/崩溃恢复、覆盖范围、与新凭据签发并发时的语义、失败告警及最长生效延迟。PENDING 的可靠落库不等于撤销完成，不能据此向浏览器返回 LOGIN。供应商和目标环境尚未确定不阻止本地补齐这些条件，但真实投递与公网启用保持关闭。

## 撤销执行内核与认领恢复（2026-10-19）

`infrastructure/job/PublicPasswordResetRevocationDispatcher` 处理一个已知可信待办键，不接受浏览器调用；有界扫描调度见恢复数据库契约的「有界扫描与调度」。先检查默认关闭开关与撤销端口就绪状态，再进行 Redis 原子执行登记；重复触发在数据库前返回，登记失败停止执行。登记通过后用短事务条件更新认领 PENDING/到期 RETRY/已过期 PROCESSING：attempt_count、claim_version 各递增一次，保存 lease_expires_at；重新读取当前事务所持锁行以取得本次版本，然后提交认领事务。

外部调用位于数据库事务之外。只有就绪适配器确认约定范围的撤销已经生效才正常返回；异常仅记录 RETRYABLE 或 EXHAUSTED，不保存异常正文。未耗尽则按 next_attempt_at 退避，耗尽进入 FAILED；最后一次尝试宕机也会在后续调度发现认领过期时进入 FAILED。当前不提供自动清零预算或人工重放接口。只有 status=PROCESSING、claim_version 相等且认领未到期时，才能更新完成/失败；过期执行者即使晚返回也不能确认完成或覆盖新执行者状态。

新增字段时间均为 UTC Unix 毫秒。默认策略为关闭、最多 5 次、认领 60 秒、失败退避 30 秒、每次数据库事务超时 15 秒。配置通过 spark.iam.public-account.revocation 绑定，构造时校验范围并固定快照。实际适配器需有小于认领有效期的有界调用超时；执行内核本身不会通过线程中断假装取消已经发生的外部副作用。

数据库认领版本只保护本地待办结果，不是外部凭据 fencing。`PublicPasswordResetCredentialRevoker` 实现必须保证 tenant/flow 稳定操作幂等、改密版本的固定目标及并发新凭据语义；不能简单复用现有“删除当前全部凭据”的同步扫描。唯一生产实现 UnavailablePublicPasswordResetCredentialRevoker 始终不可用并拒绝执行，所以开关误开也不会认领或消耗待办预算。有界扫描已补齐；实际撤销、完整超时与时效及撤销完成结果恢复尚未完成，真实投递仍关闭。

### 密码重置同库提交组件（2026-10-20）

`PublicPasswordResetCommit / PublicPasswordResetCommitService` 在 `application/service` 编排用例，接收已固定的 PASSWORD_RESET 操作比较材料、可信主体、启动版本、持久化渠道值和编码后的新密码。浏览器证明、PROCESSING 完整请求比较和恢复渠道校验仍为入口前置条件。应用服务通过 `PublicRecoveryPasswordWriter` 端口以固定租户、主体、启动版本及渠道副本调用条件改密，在 journal 锁内事务追加撤销待办并写最小 PASSWORD_RESET 结果；`PublicRecoveryPasswordWriterImpl` 在 `infrastructure/repository` 映射 Entity 并复用现有仓储，以 `MANDATORY` 加入已有可写事务，应用服务不依赖持久化实体；条件失败或待办冲突抛异常，所有业务写入回滚。完成重试返回原结果，不再更新密码或追加待办。用户行版本溢出在写入前拒绝。

该组件已接入公开 resetComplete；PASSWORD_RESET 只表示密码及撤销意图已提交，不能作为 LOGIN 的充分条件。Redis PROCESSING、只读恢复和前端等待语义已同步接入，撤销完成前不得由通用结果映射误返回 LOGIN。该组件不调用现有同步全量凭据删除方法，不绕过真实版本感知适配的剩余门槛。

### 公开密码重置 PROCESSING 与等待契约（2026-10-20）

resetComplete 不再声明外层事务，也不消费并删除验证码状态。claimProcessing 将完整请求（含密码及固定 REVOKE_REQUIRED_V1 策略）与既有固定主体、启动版本及渠道摘要绑定，首次验码后删除验证码并保留比较材料和硬截止。相同请求重试先查询已提交操作结果，避免因改密后用户版本变化拒绝合法重试；未提交时核验固定主体及受控渠道，再调用同库提交端口。异常仅返回通用拒绝，PROCESSING 保留，预算不退还。

新公开链路要求租户明确启用 revokeSessionsAfterReset；false/null 在启动、发码及提交前拒绝，不覆盖策略，也不调用旧同步全量删除。当前只对“必须撤销”策略提供提交能力。渠道及挑战生产适配仍不可用，真实投递保持关闭。

提交及只读恢复统一返回 PASSWORD_RESET_PENDING / WAIT_FOR_REVOCATION，不返回主体、请求比较材料或写入票据，也不宣称可登录。恢复先通过 Cookie、CSRF 与独立预算，再只读数据库。前端保留页面内恢复证明，清除密码/验证码，隐藏重置表单和登录完成入口；仅显式查询状态，无后台轮询、邮件重发或自动写重试。已收到待处理结果后，即使后续服务端返回可写许可，客户端也拒绝再次提交密码。页面离开清空证明。真实撤销适配及完成查询尚未实现，因此当前该分支不会推进为 LOGIN。

### Mapper 可维护性整理（2026-10-20）

撤销待办的普通插入、按 tenant/flow 读取，以及操作记录的已完成结果投影，使用 MyBatis-Plus 生成 SQL；匿名专用方法忽略隐式租户，查询条件显式包含完整可信联合键。结果恢复只选择 subject_id/result_code，不加载比较材料。联合主键不映射为单列 TableId，禁止使用按单主键增删改查方法。

操作预留的双方言冲突语法、事务行锁、结果条件提交，以及撤销认领/耗尽/确认/失败转换，集中在 mapper 根目录的两份 XML，通过现有 mapper-locations 加载。重复联合键和有效认领条件用 SQL 片段复用，不在 Java 注解中拼接长语句。隔离双库测试加载同一份生产 XML，避免复制测试 SQL；同时启用真实租户拦截器并提供不匹配的隐式租户，验证显式绑定边界。

本轮只调整 SQL 的表达与位置，未引入 LockTemplate，也未改变行锁事务、重试次数、租约或外部凭据幂等要求。未来若使用 LockTemplate 协调扫描批次，仍需保留数据库唯一约束和原子状态转换。

## 真实撤销的已确认方向（2026-10-20）

源码确认 `SsoSessionService.revokeByPrincipal` 删除主体当前全部会话；旧 `PasswordResetSecurityService` 枚举租户客户端并调用 `AuthorizationService.remove`，没有固定凭据世代范围，也没有有界分页或稳定操作级完成证明。直接复用会让延迟重试删除本次重置后的新会话，因此生产 Unavailable 适配继续保留。

建议引入独立凭据世代号，而非复用可能因资料修改递增的用户行 version；同库改密时固定推进世代，并让认证、SSO 恢复、授权码与刷新路径消费可信世代快照和服务端撤销边界。迟到旧执行者只能推进已固定的撤销边界，不能删除后继世代。用户已确认采用该方向，授权联动 spark-iam；需制定具体 ADR 与迁移/兼容方案，并按阶段实现及验证。

用户已确认：已签发 JWT 必须通过资源服务器在线世代校验立即拒绝旧 Token，完成联动前不得启用。不能把授权存储删除描述为离线 Token 立即失效；两者决定最终完成响应的覆盖范围。目前只保留 WAIT_FOR_REVOCATION，不提前返回 LOGIN。

## 基础密码注册边界（2026-10-20）

用户已收敛范围：本期只做内网公开注册的基础安全。`tenant_login_policy.registration_methods=password` 时开放用户名密码注册；`SELF_SERVICE` 直接返回 ACTIVE，`APPROVAL_REQUIRED` 返回 PENDING_APPROVAL，`DISABLED` 关闭。不接入邮件、短信、图形验证码、外部挑战供应商、新中间件、新角色模型或更大配置面；密码重置代码保留但继续受既有开关关闭。

密码注册沿用匿名 Cookie、CSRF、动作票据、Origin/Fetch Metadata、限流、Redis PROCESSING 和同库操作记录。启动时绑定用户名摘要；完成时用专门的 CAS 进入 PROCESSING，并固定密码、条款、注册用户类型和审批模式，随后按数据库唯一约束提交。注册重名按用户确认返回明确“用户名已存在”；同流程已提交重试继续读取操作记录，不因账号存在改写历史。HTTP 内网 Cookie 由 `spark.iam.deployment.browser-origin` 的 scheme 派生，HTTPS 保持 `__Host` + Secure，HTTP 使用 `public-account` + 不带 Secure。
