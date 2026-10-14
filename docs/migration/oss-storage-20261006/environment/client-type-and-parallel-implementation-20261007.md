# 框架供应商类型扩展与并行实施

> 说明：本文档记录服务独立拆分之前的 OSS 结构交付（旧脚本集 0046–0049 与双库方言），该脚本集与 Kingbase 方言脚本已废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建。

2026-10-07。框架改动分别落在Sparkzxl OSS core及Phoenix OSS starter，不修改消费者供应商定义或Center管理选项。

## 框架扩展

两套框架新增OssClientType不可变值对象，内置MINIO/ALIYUN/RUSTFS，支持of(value, displayName)扩展。按value比较身份，JSON维持字符串；Configuration、发布报文与SPI键不改为对象结构。标识遵循现有16字符边界，小写字母开头，允许数字、下划线、连字符。

创建器增加默认clientType()桥接原supportClientType()，现有消费方实现仍兼容。工厂按类型注册，不同实例重复同标识拒绝；同一实例重复注册幂等。快照去除三供应商封闭名单，仍验证标识语法；没有客户端创建器或执行器SPI实现时拒绝运行。扩展类型与完整适配器由消费方提供，框架保留现有三实现。

Java8隔离缓存验证：Phoenix OSS完整44项测试，Sparkzxl OSS core完整35项，MinIO资源契约4项、RustFS资源契约5项，均零失败/错误；三个Sparkzxl供应商模块编译通过。日志分别在/private/tmp/phoenix-client-type-all-test.log、spark-client-type-all-test.log、spark-client-type-provider-test.log。没有安装或发布共享依赖，没有实际第三方账号/桶验收。

## 并行实施边界

- File：会话完整行校验和窄初始化/归属查询/INITIATING→UPLOADING CAS。先校验数据源作用域，再执行固定Mapper SQL；新入口不开放任意部分状态修改，不设普通上传大小上限。MySQL5.7完成证据、分模式、成对租约及终态提示检查落实到可调用校验器。位置登记、完成/取消、租约与清理仍未接入。全File45项回归及追加初始化证据拒绝7项定向回归通过。
- Dataflow：默认关闭的OSS数据源作用域与服务/数据源/本库ID引用。9项新增测试及start依赖链编译通过；任务授权未明确，不强行改FileUploadJob、FileContext或MQ。该交付不代表任务/MQ迁移完成。
- Center：按用户问题修复ManagedOssFileStorage手工事务及普通上传重复IO，详见独立事务和普通上传验证记录。

以上部分可独立实施；File完整上传接入依赖附件登记事务与可信主体/数据源授权，Dataflow任务/MQ接入依赖可信任务来源及原FileContext迁移。历史对象归属不能从URL猜测，真实多实例/双库验收仍另行进行。

Center最终OSS/相关服务扩大回归125项通过，日志/private/tmp/oss-center-final-parallel-test.log；普通上传IO计数与事务边界分别见o4-center-server-upload-io-20261007.md、o4-center-upload-transaction-boundary-20261007.md。各修改仓库diff检查通过，未提交或发布。

2026-10-07后续方向变更：File/Dataflow消费者上传会话与可信位置表方案废弃，本文中相应File/Dataflow“并行基础实施”不再作为当前交付目标。保留两服务的OSS配置监听装配；两表生成产物、会话校验、内容验证、任务引用及专用数据源作用域已撤销。已执行数据库对象未由代理删除。
