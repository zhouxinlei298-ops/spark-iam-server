# R-07：PAR 与交互恢复契约（Step 4 / SP2-0）

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

日期：2026-10-16。决策来源：[总体方案 §2 当前有效决策（PAR 恢复原子提交行）](036-spark-iam-overall-implementation-plan-20261015.md#2-当前有效决策)（原 §10.1 小节已随 2026-11-08 文档清理并入决策表）。
状态（2026-10-19 核对）：契约保留；相邻框架已有 bindRecoveryAndIssue 与 Redis 存储，本仓已有 PAR 存储装配及 BFF 投递。下文“草案/后续”描述属于契约设计措辞，不代表整条链路仍未实现；指定环境与跨仓恢复验收单独跟踪。
本记录覆盖 PAR 路径；不重新解释已确认的 R-07、BFF 或资源受众决策。

## 1. 现状证据与改造边界

框架当前实现：

- iam-web-core/.../AuthorizationInteractionOrchestrator.consumeRecoveryAttributes 在 authorize 调用 consumeRecoveryToken；失败忽略标记继续普通授权。
- AuthorizationInteractionRecoveryService.consumeRecoveryToken 先 consumeToken，再检查 client/redirect，再 consumeRecord；不校验当前请求的可信 tenant 参数，也不创建 request_uri。
- AuthorizationInteractionRecoveryStore 只有独立的 consumeToken/consumeRecord，没有组合提交端口。
- RedisAuthorizationInteractionRecoveryStore 对单个 key 用 Lua GET+DEL；当前 record/token 两类键没有统一 hash tag。单 key 原子不等于恢复转 PAR 的组合原子。
- InteractionRecoveryRecorder 从 recovery_attempt 继承预算；已有恢复记录 TTL 由 interactionRecoveryTtlSeconds 提供，未启用时不签发恢复凭据。
- 宿主 AuthorizationInteractionRecoveryApplicationService 返回已登记 callback、原 state、temporarily_unavailable 和 recovery_token；该回调出口继续保留。

参考测试：AuthorizationInteractionRecoveryServiceTest、InteractionRecoveryConcurrencyTest、RedisAuthorizationInteractionRecoveryStoreTest、宿主 AuthorizationInteractionRecoveryControllerTest。
现有并发测试只证明旧消费路径，不能作为 PAR 原子提交证据。

本 Step 不修改上述运行路径；Step 5 建存储边界，Step 6 接入 PAR，Step 7 切换 authorize，Step 8 接入 BFF。
历史 ADR 的 authorize 直接消费口径对 PAR 路径由本决策替代；未强制 PAR 的旧路径迁移范围见待明确项，不擅自扩大删除。

## 2. 冻结约束

1. 客户端收到恢复回调后验证原本地事务/state，再生成新 state、nonce、PKCE S256；不得复制旧认证材料。
2. recovery_token 只作为服务端 PAR 表单扩展参数提交，不能放在浏览器到 authorize 的参数中。
3. PAR 先验证客户端认证、完整授权参数及可信 client/tenant/已登记 redirect 绑定；任一验证失败不得消费预算或恢复凭据。
4. 成功提交必须在同一存储原子操作内完成：校验当前恢复凭据及预算、消费凭据、预算 0→1、创建 request_uri、记录 lineage。禁止先消费再另存 PAR。
5. authorize 只消费 request_uri；可信恢复 lineage 从已存记录取得，不能再次消费 recovery_token，也不相信请求侧 lineage/tenant/recovery_attempt。
6. 每条 recovery chain 最多一次自动重启；计数发生于 PAR 提交成功，不等待 authorize。后续过期、未访问、交互创建失败、网络断开或回滚部署都不恢复预算。
7. request_uri 的 TTL 只覆盖到 authorize 的原子消费时刻；后续登录/Consent/MFA 使用新 interaction 的生命周期。
8. 恢复凭据及 request_uri 明文仅在必要的协议传输中存在，不写日志、指标、审计或存储键；存储引用使用摘要。新 PAR 记录不保留 recovery_token 明文。

## 3. 状态转换表

下表是逻辑状态，不要求后续存储实现引入同名数据库列。预算是链级事实，不能随 request_uri TTL 删除而被重建。

| 当前状态 | 事件/前置条件 | 成功后的状态 | 副作用与失败语义 |
| --- | --- | --- | --- |
| RECOVERABLE，预算0 | 受控恢复提示验证成功 | TOKEN_ISSUED，预算0 | 下发/更新当前 token 摘要；旧 token 作废；不重置 TTL、不消费预算 |
| TOKEN_ISSUED，预算0 | PAR 认证及授权参数校验通过，绑定/有效期正确 | PAR_READY，预算1 | 同一原子提交消费 token 并创建 request_uri/lineage |
| TOKEN_ISSUED，预算0 | 验证不通过、跨 client/tenant/redirect、过期/未知 token | 原合法状态保持 | 不创建 PAR；对外通用 invalid_request（认证失败按认证契约） |
| TOKEN_ISSUED，预算0 | 原子提交明确失败 | 原状态保持 | 不允许半提交；存储故障失败关闭 |
| PAR_READY，预算1 | authorize 绑定正确且 URI 未过期，原子消费成功 | PAR_CONSUMED，预算1 | 单次返回已验证授权参数与 lineage；创建新 interaction，继承 recovery_attempt |
| PAR_READY，预算1 | request_uri 未被访问直到过期 | CHAIN_ENDED，预算1 | URI 失效；不重新签发本链恢复 token；下次由用户全新发起 |
| PAR_READY，预算1 | 错误 client/tenant 试图消费 | PAR_READY，预算1 | 拒绝且不销毁合法 caller 的引用 |
| PAR_CONSUMED，预算1 | URI 重放/并发第二个消费者 | 不变 | invalid_request；不得创建第二个 interaction |
| PAR_CONSUMED，预算1 | interaction 创建失败或再次超时 | CHAIN_ENDED，预算1 | 不返还 URI、不恢复预算；受控失败页引导全新授权 |
| 任意已用预算状态 | 再次尝试本链自动重启 | 不变 | 通用 invalid_request；不得绕过为普通授权 |
| 任意状态 | 存储提交结果不确定（如提交后连接中断） | 以存储结果为准 | 不返回成功、不自动补偿/重试；链可能已结束，用户全新发起 |

全新用户发起是新本地事务和新授权链，不得携带旧恢复凭据或继承伪造的恢复状态。

## 4. HTTP 接口草案

### POST /oauth/par

Content-Type 为 application/x-www-form-urlencoded；客户端认证沿用已登记策略。
恢复参数是既有 OAuth 授权参数加可选 recovery_token；BFF 第一版认证固定 client_secret_post。
client/tenant 由已认证注册及服务端可信上下文派生，redirect 必须精确匹配当前登记及恢复绑定。
先验证授权参数再进入组合提交；resource/audience 由登记目录与绑定判定，不由恢复标记豁免。

成功：201，JSON 包含 request_uri 和 expires_in；敏感响应禁止缓存。expires_in 表示存储提交后的剩余有效期，不重用 recovery token 剩余时间作为 URI TTL。
TTL 已由用户在 Step 5 确认：默认 60 秒，允许 10～300 秒（见 §8）。示意：

```json
{"request_uri":"urn:ietf:params:oauth:request_uri:<opaque-reference>","expires_in":60}
```

上例 60 仅演示正整数响应类型，不是配置默认值。
服务端提交成功但客户端未收到响应时，不允许用同一恢复 token 再拿第二个 URI；回到受控失败出口。

### GET /oauth/authorize

PAR 浏览器跳转仅包含 client_id 和 request_uri。未知/重复或冲突参数按请求校验拒绝；不能用 query 覆盖存储的 redirect、state、nonce、scope、resource、PKCE 或恢复 lineage。
强制 PAR 但无 URI、或强制 PAR 直接带 recovery_token：invalid_request，不创建 interaction。
对已经携带 request_uri 的请求，也不允许同时携带 recovery_token，避免两个一次性入口。
只有绑定校验及原子消费成功后才能进入 interaction。未建立可信 callback 时不得向请求任意地址重定向。

## 5. 存储端口草案（逻辑签名，不是已发布 Java API）

```text
push(validatedAuthorization, authenticatedClientTenant, ttl)
    -> IssuedRequestUri | StorageUnavailable

bindRecoveryAndPush(recoveryTokenHash, validatedAuthorization,
                    authenticatedClientTenant, expectedRedirect, ttl)
    -> IssuedRequestUri | RecoveryRejected | StorageUnavailable

consumeRequestUri(requestUriHash, authenticatedClientTenant)
    -> ValidatedAuthorizationWithTrustedLineage | RequestRejected | StorageUnavailable
```

ValidatedAuthorization 为完成协议校验的不可变值，不能以任意 Map 或浏览器 tenant 参数替代。
IssuedRequestUri 只含新引用及正整数剩余期限；lineage 至少可追踪原交互、同一恢复链、client、tenant、预算1。
RecoveryRejected 内部可以分类，公共结果必须合并；失败结果不能用 Optional.empty 静默表示“继续普通授权”。
consumeRequestUri 的绑定验证与一次性消费也必须在同一原子边界内，拒绝错误 caller 时保持合法记录不变。

Step 5 必须证明 Redis 的组合原子性：不能串联现有两次 GET+DEL 后再 SET。
Redis Cluster 的跨槽问题、同槽键布局或单记录结构须在实现前明确；本步不把现有无 hash tag 的键宣称为可原子组合。
需要保留逻辑预算事实或等价的不可再签发约束，保证恢复提示并发重签不能把已消费链重建成预算0。

## 6. 冻结错误契约

| 触发 | 对外表现 | 副作用 |
| --- | --- | --- |
| 无效客户端认证 | 现有 OAuth invalid_client / 认证方式对应 HTTP 状态 | 不读取/泄漏恢复记录，不创建 URI |
| recovery token 未知、过期、重放、预算用尽、绑定错误 | PAR 400 invalid_request，统一描述 | 不继续普通授权，不泄露具体存在性 |
| 强制 PAR 缺 URI、混用恢复 token，URI 过期/重放/跨绑定 | authorize invalid_request | 不创建 interaction；错误出口只用受控或已验证地址 |
| 非恢复相关授权参数错误 | 既有 OAuth 错误，如 invalid_request/invalid_target | 不消费恢复 token/预算 |
| 存储不可用、提交不确定 | 受控服务端失败；不返回 201，不回退裸 authorize | 不补偿已提交预算 |
| 恢复回调提示 | 既有 temporarily_unavailable + 原 state + recovery_token | Client 校验事务后只允许一次自动重启 |

不新增公开 recovery_expired/recovery_replayed 等枚举；内部原因只使用不含 token 的分类与摘要。
存储故障的具体 HTTP/OAuth 错误映射在 Step 6 统一冻结，本步未自行选取新的公开错误码。

## 7. 后续必过测试矩阵（本步仅清单，未执行这些新测试）

| 编号 | 场景 | 必须证明 | 交付步骤 |
| --- | --- | --- | --- |
| R01 | 正常恢复转 PAR | token 消费、URI 创建、预算1及 lineage 同时成立 | 5/6 |
| R02 | 同 token 并发 PAR | 仅一次成功；没有两个 URI | 5 |
| R03 | 恢复提示重签与 PAR 并发 | 不能复活预算0，旧 token 不可重用 | 5/7 |
| R04 | 校验/写入失败注入 | 无半提交；无消费后丢失 URI 的独立写窗口 | 5 |
| R05 | 提交成功后连接中断 | 预算不返还，重试通用失败 | 5/6/8 |
| R06 | 未知/过期/重放/跨 client/tenant/redirect | 公共错误一致；错误 caller 不销毁合法记录 | 5/6 |
| R07 | 无效授权参数/认证 | 不消费恢复 token 或预算 | 6 |
| R08 | URI 并发消费/过期/重放/跨绑定 | 最多一次进入 interaction，失败无 interaction | 5/7 |
| R09 | URI 过期或无人访问 | 不能再次自动恢复同链；新用户发起可用 | 7/8 |
| R10 | login/none/consent + MFA/Consent | 新 state/nonce/PKCE，恢复标记正确继承，不跳过认证准入 | 7/8 |
| R11 | 强制 PAR 缺 URI/混参 | invalid_request，无旧入口降级 | 7 |
| R12 | Boot2/Boot3、序列化、共享存储与节点切换 | 字段同源、lineage/预算不丢失 | 5/7/8 |

## 8. 未明确项、默认关闭与回滚

- Step 5 用户已确认 TTL：默认 60 秒，10～300 秒，配置键 spark-iam.authorization-server.par.request-uri-ttl-seconds；越界或非整数启动失败。
- Step 5 用户已确认兼容单机、Sentinel、Cluster；实现按可信 client/tenant 摘要划分 hash tag，组合事务键同槽。真实 Cluster/Sentinel 故障切换验收仍待目标部署阶段执行。
- 非强制 PAR 客户端的旧 recovery_token authorize 路径何时彻底移除仍未明确。Step 7 已完成切换边界：携带 `request_uri` 的请求在授权端点只消费引用、并拒绝同时携带 `recovery_token`；未携带 `request_uri` 的直接参数链路（含旧 `recovery_token` 消费）保持原语义（[现行专题：par-recovery-r07-contract-step4-20261016](037-par-recovery-r07-contract-step4-20261016.md)）。
- 存储不可用的 HTTP/OAuth 错误映射已在 Step 6 冻结：`POST /oauth/par` 一律返回 500 `server_error`，不外发内部错误码或描述、不返回 `iam_error_code`，也不回退普通授权；Step 7 消费路径上的存储故障必须沿用同一语义（[现行专题：par-recovery-r07-contract-step4-20261016](037-par-recovery-r07-contract-step4-20261016.md)）。

本步不新增配置、不启用 PAR、不改 Nacos 或已有恢复 TTL。后续必须保留既定默认关闭和客户端级灰度；强制 PAR 已打开的 client 不得因能力关闭而静默退回裸 authorize。
本步回滚仅撤回文档/计划标记；后续实现回滚不得恢复已用预算或复活旧凭据。未被 authorize 消费的 URI 和提交不确定的恢复链不补偿，由用户全新发起。

## 9. Step 4 验证与文件清单

仅变更本契约、总体方案 SP2-0 状态、PAR 专项 S0 状态。本步无 Java、SQL、配置、端点或存储代码改动。
已静态核对既有恢复服务/端口、内存并发测试、Redis 单 key 脚本、宿主回调出口与总体 §10.1；检查文档链接及差异空白。
未运行 Maven：文档冻结不宣称新状态机已通过单测或运行验收。未提交、发布、执行数据库迁移或外部环境操作。
两仓分支/HEAD 沿用本轮现场：spark-iam feat-passkey / 51e0efb74264cfa7d3cef9819170d9402d530a55；宿主 master / 1ee607d04bdc24674426dd00dc552611088c2adf。两仓已有改动全部保留。
