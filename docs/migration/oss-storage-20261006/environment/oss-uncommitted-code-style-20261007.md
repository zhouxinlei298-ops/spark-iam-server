# 未提交OSS源码规范收尾

## 范围

2026-10-07按用户要求检查Center及Sparkzxl/Phoenix两个框架的未提交OSS相关Java改动，包含Center现有普通文件、分片、头像入口及BFF租户切换策略。仅整理本次OSS相关未提交源码，不修改IDE配置或其他领域代码。apollo-file、apollo-dataflow保持现有工作区，不修改或清理。

## 修正

- 补充公开方法与构造器的职责、参数、返回值说明，补齐嵌套类型的作者和日期；接口实现继承已有契约说明。
- 修正复制后失真的注释：桶检查完成写入不是上传会话完成、仓储保存返回配置定义、配置查询函数不是下载回调、密钥文件参数不是通用操作输入。
- 统一显式导入、控制流大括号与AOSP格式，简化无冲突的全限定类型；实例字段creatorMap使用普通字段命名。
- Center读取地址有效期提取为秒单位常量，业务附件用途引用既有领域枚举；去除重复normalize调用。
- 现有FileOperateController使用唯一构造器和final依赖，不再字段注入。
- 两框架JdbcOssConfigProvider保留公共类型兼容，明确由消费方提供查询函数与事务管理；框架不直接访问JDBC。补充查询回调空值校验及回归断言。

## 持久化与事务检查

受查Center OSS实现通过MyBatis-Plus仓储和Mapper持久化，未发现JdbcTemplate、java.sql连接、手动getConnection、TransactionTemplate或PlatformTransactionManager创建事务的实现。框架配置查询缓存也未发现上述调用。

保留必要的Spring声明式短事务：管理配置及发布入队原子提交、上传附件及意图登记、任务领取与完成。ManagedOssFileStorage使用NOT_SUPPORTED，供应商远端请求在数据库事务外；Nacos发布和桶检查由worker在领取事务返回后执行。TransactionSynchronization用于凭据文件提交保留／回滚清理，不负责创建事务。不得为消除事务注解而破坏附件登记或发布状态一致性。

## 验证

- Center相关回归130项通过，日志/private/tmp/oss-center-style-test.log。
- BFF租户切换应用服务1项通过，日志/private/tmp/oss-style-bff-access-test.log。
- Phoenix OSS模块50项通过，日志/private/tmp/phoenix-oss-style-test.log。
- Spark OSS Core 41项通过，MinIO 4项、RustFS 5项通过，Aliyun编译通过；供应商依赖链额外SPI 1项通过，日志/private/tmp/spark-oss-providers-style-test.log。
- 本轮受查源码公开方法Javadoc缺失／参数与返回值标签、通配符类型导入检查完成；三个仓库diff空白检查通过。

本轮为源码与测试验证，没有启动或重启业务服务，没有安装／发布共享框架依赖，也没有真实Nacos或OSS联调。
