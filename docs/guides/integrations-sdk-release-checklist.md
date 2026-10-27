# Integrations SDK 发版核对清单（administration-api 异常族合并）

日期：2026-10-27　状态：随下次发版执行
背景：错误处理轻量化 P1 将 integrations 契约异常族合并为 `AdministrationException`（基类由抽象变具体）
+ Unauthenticated/Forbidden/NotFound 三个类型级子类，`ConflictException`/`TimeoutException` 等 7 个
类型与两个中间基类删除（spark-iam-server 提交 809a215）。

## 变更内容（对消费方的影响面）

| 变更 | 影响 |
| --- | --- |
| `AdministrationException` 抽象 → 具体 | 消费方如按旧码 `extends AdministrationException`（不可能，原为抽象）或捕获它：**捕获语义不变**（新抛出的具体基类仍被旧 catch 命中） |
| 删除 `ConflictException`/`RateLimitedException`/`TimeoutException`/`UnavailableException`/`ServerException`/`ProtocolException`/`TransportException` | 消费方**按具体类型 catch**（如 `catch (ConflictException e)`）会编译失败或运行时 `ClassNotFoundException`；须改按 `AdministrationException` + `errorCode()` 判断 |
| 删除 `AdministrationClientException`/`AdministrationServerException` 两个中间基类 | 按中间基类 catch 的代码须改按基类 |
| `TokenEndpointErrorPolicy` 等框架侧类已删除 | 宿主直调（已核查为零）无影响 |

## 已核查的消费方（2026-10-27）

| 消费方 | 依赖方式 | 状态 |
| --- | --- | --- |
| spark-iam-server 自身（authorization-server、user-web-bff、client-dubbo/http） | 同仓同版本 | ✅ 同步升级，2053 测试全绿 |
| apollo-iam-server（iam-business / iam-bootstrap） | `org.apollo:administration-api:${administration-sdk.version}=1.0.0-SNAPSHOT` | ⚠️ **发版前必须同步重建**：其 `BusinessLayerContractTest` 已断言 `org.apollo.integration.admin..` 包形态，旧快照与新 provider 同跑会在 Dubbo 反序列化处失败 |
| apollo-user-center | 全仓 grep 无 administration-api 依赖 | ✅ 无影响 |

## 发版顺序（强制）

1. 先构建发布 `spark-iam-server` 全仓（`mvn clean install`，产出新 administration-api/starter/client-*）。
2. 立即重建 `apollo-iam-server`（拉取新 SDK 快照，`mvn clean install`）——两步不得隔夜，SNAPSHOT 漂移窗口内旧消费方连新 provider 会出现异常反序列化降级。
3. 验证 Dubbo 链路一次管理面调用（创建/查询任一接口），确认错误路径无 `ClassNotFoundException: ...ConflictException`。
4. 若有外部消费方（本工作区之外），按同规则通知其升级后再切流量。

## 判定标准

- 新 provider + 新消费方：全部正常。
- 新 provider + 旧消费方（按具体异常类型 catch）：**受影响**，Dubbo 反序列化失败降级为泛化异常。
- 新 provider + 旧消费方（仅 catch AdministrationException 基类）：**不受影响**（基类 catch 兼容新增具体类）。

此清单并入下次发版流程后可归档。
