# OSS clientType 扩展：实现基线与剩余验收

- 状态：**Sparkzxl 当前源码已存在类型实现；发布与消费方验收待核实**。
- 核对日期：2026-10-19；本轮只读核对，没有修改外部框架。

## 1. 已核实

相邻 `sparkzxl-framework/sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/OssClientType.java` 已定义不可变类型值对象、MINIO/ALIYUN/RUSTFS 内置类型及 JSON 映射。不能再把整个专题标记“尚未实施”。

[OSS 验证结论](../verification/oss-storage-acceptance.md) 记录 Sparkzxl 与 Phoenix 的实现；Phoenix 当前源码、发布版本和实际消费构件本次未核实。源码存在不等于仓库制品已发布或部署已更新。

## 2. 保留边界

框架拥有类型值对象与供应商 SPI，消费方不得另造同义类型体系。发布分发、用途/租户授权、快照和附件规则仍归宿主；新增供应商不等于已安装对应客户端实现。

## 3. 剩余任务

| 任务 | 当前状态 |
| --- | --- |
| 核对两套框架具体测试与提交版本 | Sparkzxl 类型源码已读；其他证据待核实 |
| 核对发布制品和消费方解析依赖 | 待验证，不以历史记录替代 |
| 对接管理选项与真实供应商适配器 | 按实际需求独立实施，不能据类型存在宣称联动完成 |
| 供应商上传、分片、签名读取与失败回归 | 参考历史记录，目标环境需独立验收 |

[现行专题：oss-client-type-extension-plan](022-oss-client-type-extension-plan.md) 仅供追溯；不重复实施已有类型。
