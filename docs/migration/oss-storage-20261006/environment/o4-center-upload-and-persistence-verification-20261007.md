# O4 Center上传链路与持久层修正（2026-10-07）

> 说明：本文档记录服务独立拆分之前的 OSS 结构交付（旧脚本集 0046–0049 与双库方言），该脚本集与 Kingbase 方言脚本已废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建。

本轮完成Center受控附件链路的一段实现，O4整体仍未完成。供应商clientType保持框架当前内置实现，扩展契约仅作为已批准的后续框架计划。

## 当前实现

- 普通上传、直传初始化、续传、完成、取消及下载委托传输无关的OssFileStorage端口；HTTP MultipartFile与Servlet响应留在接口层。个人头像入口同步适配上传模型，保留现有路由与消费端限制。
- 会话固定可信租户、主体、配置、位置版本和格式策略。MD5参数仅为归属范围内的查询提示，不进行跨主体去重；供应商上传ID仅保存在服务端。
- 完成阶段检查真实分片、对象大小、实际内容、SHA-256；经过验证的字节写入未签发PUT地址的最终对象，再登记附件。持久化定位为oss://client/object，返回的GET地址短期有效，不应作为稳定定位保存。
- 到期清理使用持久化位置和租约，不继承请求线程上下文。parts_json保存verifiedParts和promotedObjects；保留已登记附件的最终对象。
- apollo.oss.runtime.enabled未开启时附件操作拒绝执行；不得回退隐式默认目标。消费端max-object-bytes默认2GiB，未增加平台文件大小策略。

## 持久层与工程整理

删除本轮OSS四个适配器的JdbcTemplate访问：ManagedOssFileStorage、DatabaseOssBucketCheckQueue、DatabaseOssPublicationCatalog、OssManagementRepositoryAdapter。操作进入对应MyBatis-Plus Mapper及XML固定SQL；普通会话插入使用BaseMapper.insert。保留行锁、版本CAS、防护令牌、短事务及远端调用在事务外的边界；不传入动态SQL片段。

全局管理与后台查询显式忽略请求租户拦截；用户会话查询在SQL中限定可信租户与主体。补齐本轮OSS类注释、作者zhouxinlei、时间、关联类型及方法/参数说明，统一四空格AOSP Java格式。参数含义区分上传提示与Nacos内容CAS摘要。

## 验证

- JDK8、隔离Maven仓库，Center选择性反应堆回归120项通过，包括上传/清理、真实内容验证、下载范围、头像、桶队列、发布目标、配置管理与架构边界。
- 新增OssPersistenceMapperContractTest解析四份Mapper XML，校验租约/归属/版本SQL条件、重复参数绑定、固定SQL、分片路由/健康Bean保留及OSS适配器不使用JdbcTemplate。
- 0046–0048合并基线静态校验通过；没有执行数据库迁移。
- 最终格式整理后再次运行上述测试，120项通过、反应堆BUILD SUCCESS；另有格式干跑检查与git diff --check通过。最终日志：/private/tmp/oss-o4-center-delivery-test.log。

历史非OSS JDBC仍存在于工单/外部数据源、租户数据删除/缓存清理、历史保护字段迁移/锁仓储和IAM留存作业。用途不同，本轮未改动。

## 尚未完成

- 未执行真实数据库、Nacos、桶、浏览器或多实例验收；Mapper解析和模拟执行不代表双库真实锁行为已验证。
- File独立数据库附件归属/定位模型、Dataflow任务/MQ上传链路尚未迁入本轮实现。
- SDK初始化远端分片后、返回供应商ID前失败的孤儿会话恢复尚需供应商生命周期机制。
- 清理仍依赖WRITE资格；目标禁写或范围撤销时保留重试，独立受控清理能力待完成。
- 分片签名批量续期协议、历史未确认位置迁移、稳定定位及短期GET刷新在业务消费端的联动待完成。
- 供应商账号管理、O5/O6及审计归档启动门禁仍未关闭。

本轮没有提交、推送、发布依赖、写Nacos或操作Bucket/账号。
