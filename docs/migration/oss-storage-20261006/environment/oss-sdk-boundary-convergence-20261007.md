# OSS SDK与Apollo业务边界收敛

日期：2026-10-07。范围：apollo-user-center、sparkzxl-framework/sparkzxl-oss、phoenix-framework/phoenix-oss-starter。apollo-file、apollo-dataflow按用户要求冻结，本次不改动。

## 实现

两个框架移除`distribution`包3个发布类型和`secret`包6个凭据类型。唯一的Apollo实现及对应测试迁入Center：

- `org.apollo.oauth.administration.platform.infrastructure.oss.runtime`：`OssPublishedRuntime`，负责配置消费与业务授权。
- `org.apollo.oauth.administration.platform.infrastructure.oss.publication`：`OssRuntimeSnapshot`、`OssSnapshotCodec`，负责发布文档契约。
- `org.apollo.oauth.administration.platform.infrastructure.oss.secret`：凭据对象、解析接口、本地解析器及环境变量、受控文件、AES-GCM密封文件实现。

Center的Nacos订阅、发布文档构造/校验、管理环境、桶检查、上传和读取调用方全部改用本地实现。发布文档schemaVersion、摘要、引用格式、绑定语义、持久化字段和API返回保持原契约，不需要数据库迁移或配置重新发布。

框架客户端工厂保留`refresh(version, configurations)`原子刷新、配置版本冲突拒绝、失败保留原目录、在途操作租约和旧客户端延迟关闭。新增`requireConfigurationSnapshot()`仅控制是否允许配置提供器回退；移除`requirePublishedSnapshot(Clock)`和带发布有效期的三参数`refresh`。发布有效期与服务/租户/用途/读写授权由Center的`OssPublishedRuntime`在建立业务操作域前校验；业务调用不能绕过该运行时。

SDK配置创建前仍校验AccessKey/SecretKey是否完整；不再依赖业务凭据对象。供应商标识校验接受合法消费方扩展。两个框架移除发布解析专用SnakeYAML依赖，Phoenix另移除不再使用的JDBC starter依赖；生产只显式依赖Jackson annotations，databind保留在测试作用域。Center显式声明SnakeYAML 2.5，保留既有安全解析行为。

## 验证

- Spark OSS Core：27项通过，clean test/package成功。
- Spark MinIO：4项通过；RustFS：5项通过；Aliyun及OSS starter编译成功。
- Phoenix OSS starter：36项通过，clean test/package成功，包含MinIO/RustFS资源生命周期回归。
- Center：149项通过，包括迁入的快照与凭据测试、订阅/发布/授权/上传/下载回归、枚举与Mapper契约，以及确认旧框架类型不可加载的边界测试。

- Center架构约束：3项通过，覆盖Spring配置位置及请求上下文隔离。
- 三个仓库`git diff --check`通过；框架源码不再引用已移出的发布/凭据类型。

日志：`/private/tmp/oss-boundary-spark-test.log`、`/private/tmp/oss-boundary-spark-providers-test.log`、`/private/tmp/oss-boundary-phoenix-test.log`、`/private/tmp/oss-boundary-center-test.log`、`/private/tmp/oss-boundary-center-architecture-test.log`。

最初验证时，为确认Center真正使用收敛后的SDK，Spark Core仅安装到`/private/tmp/oss-file-generated-maven`隔离缓存，没有安装到共享Maven缓存，没有发布远端。源码测试不证明当前运行进程已经加载本次SDK；未重启服务，未执行数据库或Nacos写入。

## 暂缓项与升级限制

File、Dataflow现有代码仍引用已移出的框架发布/凭据类型和旧工厂接口。当前不修改、不清理这两个仓库。恢复开发后，应在各自业务侧实现配置监听与凭据解析，再将已解析配置交给SDK；完成迁移前不得升级到本次收敛的框架包。两个框架的`docs/sdk-boundary.md`已说明迁移方式和接口变更。

## 格式与注释复核

本轮43个Center源码/测试文件及两个框架各3个文件统一AOSP格式，整理字段与类级Getter、显式导入、控制语句大括号，移除Getter模板注释并补齐公开方法说明。格式器dry-run通过；Center149项、Spark27项、Phoenix36项回归通过。业务授权与凭据解析规则保持原行为。验证日志：`/private/tmp/oss-format-center-test.log`、`/private/tmp/oss-format-spark-test.log`、`/private/tmp/oss-format-phoenix-test.log`。

## 默认本地依赖同步与职责目录

2026-10-07用户报告`requireConfigurationSnapshot()`无法解析。通过javap确认默认仓库`/Users/zhouxinlei/Documents/maven/repository`中的旧Core仅有`requirePublishedSnapshot(Clock)`，临时缓存才包含新方法。已将本次Spark OSS Core、MinIO、RustFS、Aliyun及starter通过Maven install同步到默认本地仓库，并用该仓库完成Center回归152项。未发布远端。当前职责目录见[OSS基础设施目录说明](oss-infrastructure-layout-20261007.md)。File、Dataflow依旧冻结；恢复开发前需要适配已收敛的SDK接口。
