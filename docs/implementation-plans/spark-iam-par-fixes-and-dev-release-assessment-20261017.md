# PAR 修复与开发环境发布影响评估（2026-10-17）

## 发布结论

当前不建议直接发布整套开发环境。Administration SDK 与授权服务器部署应分别决策：SDK 所需字段已在 Nexus，授权宿主仍有运行时依赖发布和环境验收阻塞。本文未执行 deploy、push 或服务部署。

## 已修复的协议缺陷

- 共享 AuthorizationRequestValidator 在签发 PAR 前校验 resource：绝对 URI、无 fragment/user-info、客户端精确登记。授权路由复用该实现。
- PAR recovery_token 使用 bindRecoveryAndIssue 原子消耗预算；空白、重复、未知或重放拒绝，参数校验失败不消耗预算。
- PAR 交互恢复记录保存可信来源，提示阶段登记 PAR 恢复绑定，保留原到期时间；不创建旧直接授权索引，避免跨路径重复消费。
- 未知客户端携带 request_uri 的授权请求返回 400 invalid_request，避免无上下文落入 500；非授权路由保持原上下文行为。
- Boot2 与 Boot3 同步装配与 HTTP 契约测试；旧恢复记录缺少新字段时按直接授权处理。
- 运行手册 Discovery 改为当前宿主实际提供的 /.well-known/openid-configuration。

## SDK 和 provider 的影响

apollo-iam-server 使用 1.0.0-SNAPSHOT Administration starter，业务调用 User/Role/Organization Operations，当前采用 Dubbo。Nexus 的 administration-api、shared-kernel、administration-client-dubbo、administration-client-http、administration-spring-boot-starter 与修复前本地 target 的类集合及类字节一致。远端 API 已包含 UserSaveCommand.customData 和 UserPageQuery.conditionList（sharedkernel.common.AttributeCondition）。因此不能将缺少能力简单归因为 SDK 尚未发布；需要检查消费者快照缓存及 provider 实际部署版本。

发布 SDK 不会替换已经运行的应用。使用浮动 SNAPSHOT 的消费者在下一次重新解析/构建时可能获得新包，应同步 api/shared-kernel/transport/starter 家族，避免只替换单个 JAR。SDK-only 发布也不会部署 authorization-server 可执行包。

如后续确需发布 SDK，限定 reactor 为 integrations/administration-spring-boot-starter 及 -am 闭包；执行前确认 reactor 与制品版本。优先为正式交付使用固定版本，保留完整依赖清单。本文没有运行发布命令。

provider 是否具备相同映射实现仍需以部署制品确认；本地源码/远端 SDK 均不能证明运行中的 provider 已更新。发布前必须实际验证 apollo-iam-server 的相关 Dubbo 调用。

## 整体宿主发布的阻塞与已有影响

1. 开发 Nacos 已使用 oss.register=none。对应 OSS 实现目前仅本地安装；已检查 Nexus OSS core/starter，其 metadata 为 20261012004951，远端包缺少 RejectingOssConfigProvider。全新 CI 解析存在启动失败风险，需先发布对应 OSS 框架依赖并验证干净构建，不应靠本地缓存或恢复静态占位配置绕过。
2. apollo.oss.runtime.enabled 默认 false。此前本地强制 true 探测时，因无初始有效快照 health 为 503 OUT_OF_SERVICE；只有部署启用该运行时时才适用该健康风险。需核对部署开关、初始快照与 readiness，不能将有条件探测结果等同默认启动状态。
3. 开发前端根路径可访问，但 /api discovery/BFF session 曾为 502；HTTP Nacos spark-iam-server 当时为零实例。该事实不足以推断全部 Dubbo 注册状态，也不能归因为前端代码版本。应核对网关上游、服务实例与 provider。
4. 开发已完成获授权的 0008/0009 迁移：三张协议 profile 表、五条 enabled apollo-projected profile，资源/绑定仍为空。不能凭空增加资源登记。
5. 本轮 PAR 测试开关已经 CAS 回滚到原配置，BFF PAR 未打开；未更改 issuer/audience/introspection/JWKS 策略。应先在 PAR 关闭状态完成全节点升级，再验收普通登录、原有客户端、管理接口、SDK 调用，最后单独开启 PAR。新旧节点混跑不应承载新 PAR 恢复链。
6. 当前部署制品 commit 未确认，无法把整个当前 HEAD 与线上版本做完整差异归因；本轮修复不代表当前分支所有历史改动均已完成发布验收。

## 建议发布顺序

1. 确认并发布缺失 OSS 基础依赖，使用干净缓存构建宿主；保留 PAR/BFF PAR 关闭。
2. 核对现有 SDK 快照解析结果；如已有所需 API，无需重复发布相同 SDK。确需新版本时先发布 SDK 家族，再构建消费者。
3. 在开发环境部署与 SDK 对齐的 provider，验证普通登录、原有授权客户端、管理会话、Dubbo User/Role/Organization 调用和 readiness。
4. 核对实际前端 origin、issuer、回调 URI 与代理上游；完成浏览器端到端验收。
5. 全部节点一致后单独启用 PAR，验证 discovery、错误凭据、resource、恢复预算、错 caller、单次消费与过期，再决定 BFF PAR。

## 验证证据

最终构建结果见本轮补充记录；本地编译/测试不等于开发环境验收。当前未发布制品、未部署服务、未提交或推送代码。

### 最终本地 reactor 结果

| 范围 | tests | failures | errors | skipped | 结果 |
| --- | --- | --- | --- | --- | --- |
| boot2 | 2054 | 0 | 0 | 12 | BUILD SUCCESS |
| boot3 | 2046 | 0 | 0 | 12 | BUILD SUCCESS |
| host | 1851 | 0 | 0 | 7 | BUILD SUCCESS |

Boot2 为 JDK8 install（含测试），Boot3 为 JDK21 test，宿主为 JDK8 package（含测试）。计数来自各测试类结果；跳过项未计为实际通过。宿主包已重新构建，五个 SDK JAR 的类字节再次与 Nexus 对比一致。修复后尚未重跑开发环境浏览器/HTTP 端到端；不将本地测试当作环境验收。

补充：RedisAuthorizationInteractionRecoveryStoreTest 使用实际 genericTypedRedisMapper 验证新字段往返和旧记录缺字段，5 项测试均通过。
