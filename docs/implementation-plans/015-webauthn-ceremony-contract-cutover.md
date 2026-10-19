# WebAuthn ceremony 契约收敛发布

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

本次涉及 SparkIAM 与 Apollo authorization-server，不修改浏览器管理端 DTO 或 HTTP 路由。
协议依据为 WebAuthn 注册/断言验证：完成验证使用原始服务端请求、签名数据及绑定上下文。
威胁模型覆盖跨交互完成、策略漂移、注册 UV 要求丢失、重复消费及失败状态不一致。

1. 归档当前 schema、数据库可恢复备份和实际配置，停用注册、Passkey 登录及 WebAuthn 第二因素入口。
2. 等待最长 challenge TTL（5分钟），确认 0044 预检无未到期 PENDING/VERIFYING 挑战。
3. 按 execution-manifest.json 执行相应方言的 0044 前检、DDL、后检；任何非空异常结果都停止。
4. 同一维护窗口发布新 SparkIAM 与 Apollo；禁止旧新 challenge schema/payload 双轨混跑。
5. 恢复入口，执行真实设备注册、Passkey 登录、主体绑定第二因素，以及未知/停用凭据和重复消费回归。

0044 增加 request_json / policy_json 并删除 flow_session_reference。历史短时挑战不补造快照，
用户重新发起。旧应用不能在新 schema 上运行，回滚需要恢复配套 schema/应用和备份，不能自动删快照列。
管理注册使用服务端根据当前 subject 派生的交互标识，框架同时校验 tenant/client/subject，
重复 start 只替换同一租户、客户端、主体的 pending 注册挑战。

本次代码交付不执行数据库迁移或外部发布；MySQL/Kingbase 与真实 Redis 多实例、浏览器设备验收需另行留证。
