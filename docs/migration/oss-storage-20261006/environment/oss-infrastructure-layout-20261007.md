# OSS基础设施职责目录

目录：`authorization-server/src/main/java/org/apollo/oauth/administration/platform/infrastructure/oss`。

| 子目录 | 职责 |
| --- | --- |
| config | Spring Bean装配、配置属性和后台任务调度装配 |
| management | 平台管理权限、管理环境及持久化端口适配 |
| publication | 发布目录、任务队列、文档契约、快照构造、Nacos发布与回读 |
| runtime | Nacos配置订阅、快照消费、有效期和租户用途授权 |
| bucket | 桶检查任务队列、执行器、S3检查及桶权限规则 |
| file | 普通/分片上传、内容验证、短事务登记、附件访问及暂存清理 |
| secret | 本地凭据解析、受控文件与AES-GCM密封文件、根密钥读取 |

`ManagedOssFileStorage`保留上传与文件地址读取能力，位于file目录。`OssPublishedRuntime`位于runtime目录；快照结构和编解码属于发布文档契约，位于publication目录。测试同步按生产职责移动，调用方及全限定引用已更新。OSS根目录不再堆放实现类，未保留旧包兼容类。

## 本地SDK接口报错

`factory.requireConfigurationSnapshot()`报错原因是默认Maven仓库仍缓存旧Core，源代码和临时测试缓存已升级。默认仓库由`/usr/local/maven/conf/settings.xml`指定为`/Users/zhouxinlei/Documents/maven/repository`。

已通过Maven install将Spark OSS Core、MinIO、RustFS、Aliyun和starter同步到该仓库；javap确认新方法存在，并已使用默认仓库完成Center编译与152项OSS/附件/架构回归。源码未删除该校验，也未恢复旧发布专用接口。IDEA如仍显示旧索引，重新加载Maven项目即可读取本次本地SDK。

首次验证先clean构建输出，以避免旧包class残留；修正两处换行全限定引用后完成回归。记录日志：`/private/tmp/oss-default-local-sdk-install.log`、`/private/tmp/oss-layout-default-center-test.log`。

未发布远端、未修改数据库、未重启运行服务；File、Dataflow源码不改动，恢复开发前需适配SDK接口。
