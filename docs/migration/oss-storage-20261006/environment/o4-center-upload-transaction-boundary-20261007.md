# Center OSS 上传事务边界修复（2026-10-07）

## 变更

`ManagedOssFileStorage` 不再注入 `PlatformTransactionManager`、自行构造 `TransactionTemplate`，也不通过回调控制持久化事务。存储适配器以 Spring 声明式 `NOT_SUPPORTED` 边界执行；经代理调用时暂停调用方事务，避免远端 OSS 操作占用数据库事务。

独立 Spring Bean `OssUploadPersistence` 提供直传初始化、普通服务器上传初始化及登记短事务，使用 `REQUIRES_NEW`、`READ_COMMITTED`、`rollbackFor=Exception.class`：

- 初始化仍在租户行锁内检查原会话、验证原续传声明、创建会话。运行时绑定只读取本地已发布快照，不执行远端存储请求。
- 登记仍在同一事务中校验租约、保存附件、执行带租约及版本条件的完成 CAS。完成 CAS 失败会使附件登记事务回滚。
- 普通上传通过 `initializeIncoming(target,file)` 在短事务中固定可信归属并登记会话，存储适配器不再复制创建会话逻辑。
- 登记使用 `OssVerifiedUploadRegistration` 参数模型，避免五个独立参数的公共 API。
- 原 Mapper 的租户、主体、状态、租约、版本条件保持不变。

扫描本域 OSS 基础设施，仅该存储适配器发现上述手工事务问题。非 OSS 的动态数据源工具不属于本轮修改范围。

## 验证

JDK 8、隔离 Maven 缓存 `/private/tmp/oss-file-generated-maven`，运行：

```sh
mvn -o -Dmaven.repo.local=/private/tmp/oss-file-generated-maven \
  -pl authorization-server -am \
  '-Dtest=*Oss*Test,FileChunkServiceImplTest,FileOperateServiceImplTest,SelfAvatarControllerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：113 项测试通过，失败 0、错误 0，`BUILD SUCCESS`。日志：`/private/tmp/oss-center-transaction-regression.log`。

新增 5 项测试通过真实 `TransactionInterceptor` 与注解属性解析验证声明式代理，覆盖：短事务传播及隔离级别、租约校验失败、附件保存后完成 CAS 失败、成功提交，以及存储适配器请求暂停事务。事务管理器和 Mapper 为测试替身；该证据不等于真实数据库回滚、外层事务恢复、行锁竞争、多实例租约验收。

未执行数据库写入、迁移、提交或依赖发布。普通服务器上传性能路径由主任务单独验证，本记录仅覆盖事务边界。

## 参数模型与普通上传初始化复验

参数模型收紧、普通上传会话创建归并后，运行 `OssUploadPersistenceTransactionTest`、`ManagedOssServerUploadTest`、`ManagedOssFileStorageTest`，23 项通过，失败 0、错误 0，`BUILD SUCCESS`。日志 `/private/tmp/oss-center-transaction-api-test.log`。新增模型和事务类、修改存储类及事务测试通过 AOSP 格式检查，`git diff --check` 通过。

普通上传新增initializeIncoming/registerIncoming两个持久化短事务，均为REQUIRES_NEW、READ_COMMITTED并回滚Exception；OssUploadPersistenceTransactionTest直接校验注解属性。存储适配器仍为NOT_SUPPORTED，远程PUT/HEAD和签名地址生成不占用数据库事务。
