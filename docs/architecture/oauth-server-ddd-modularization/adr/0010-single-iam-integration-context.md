# ADR-0010: 收敛 SparkIAM 集成为单一 IAM 上下文

## Status

Accepted

## Context

Apollo 的 SparkIAM 集成原先位于 `org.apollo.oauth.authorization`，但该目录同时承载密码/MFA 认证、外部身份源登录、browser interaction、OAuth/OIDC 服务端协议、租户上下文和通用模型。顶层 `authorization` 不能准确涵盖这些职责，`shared` 也逐渐成为无法判定所有权的容器。

该代码仍在同一个 `authorization-server` Maven 模块内。当前目标是让集成边界、组件扫描、架构守卫和消费方引用一致，而不是在尚未形成独立部署边界前拆分物理 Maven 模块。

## Decision

将全部 SparkIAM 集成代码收敛至 `org.apollo.oauth.iam`，它是单一的 IAM 集成上下文。其目录按职责切片：

- `authentication`：密码、MFA、认证证据、direct grant 和认证 Flow task。
- `federation`：OAuth2、OIDC、social 等外部身份源及其登录适配。
- `interaction`：browser/password protocol 的交互事务、恢复、consent 和受控输入。
- `protocol`：OAuth/OIDC 服务端协议、client/JWK、discovery、token 和安全装配。
- `context`：可信 tenant/OAuth context 的绑定和执行。
- `contract`：确实跨子域且稳定的数据契约。

删除 `shared` 作为目录和新增代码落点。现存内容按上述所有权迁移；不能明确归属的类型必须先明确其调用边界，不能以 `shared` 规避设计。

`administration` 与 `iam` 仍同处一个 Maven 模块。包迁移暴露出少量既有的直接持久化/配置依赖，不能为了让 ArchUnit 通过而将其静默忽略。`StageOneArchitectureGuardTest` 因此登记当前调用方和引用总数作为只减不增的迁移基线：新增调用方或新增引用立即失败；每次把一个调用方改为 Administration Contract 后都降低基线并移除登记。基线归零后恢复绝对禁止的 ArchUnit 规则。

## Consequences

### Positive

- SparkIAM 集成在包结构、架构守卫和组件扫描上有唯一可识别边界。
- 认证、联邦登录、交互和协议适配仍保持独立职责，避免将所有登录相关代码塞入 `authentication`。
- `shared` 不再掩盖依赖方向，跨域类型需要显式定义为 context 或 contract。

### Negative

- 此次是 breaking package rename，所有 Apollo 消费方、测试、文档和反射配置必须同步更新。
- 迁移期间 Git diff 会较大，代码审查应按包切片和编译结果确认，而非依赖逐行移动检测。
- 同模块历史债务暂以显式基线防扩散，仍需逐步改为 Administration Contract；这不是新增直接访问持久化层的豁免。

### Neutral

- 不创建新的 Maven 模块，也不改变 SparkIAM 公共 API、HTTP endpoint 或数据库 schema。
- 后续仅在部署、版本与依赖独立演进的需求明确后，再评估物理模块拆分。

## Alternatives Considered

保留 `authorization` 顶层：拒绝。它无法准确表达 federation、authentication 和 interaction 同时存在的集成范围。

将全部内容迁入 `authentication`：拒绝。OAuth/OIDC protocol、consent interaction 和 JWK/client 基础设施不属于认证职责。

保留或扩大 `shared`：拒绝。它会继续弱化类型所有权与依赖方向。

## References

- `docs/knowledge-base/oauth-server-ddd/README.md`
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/StageOneArchitectureGuardTest.java`
