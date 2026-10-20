# 数据库并发控制改造（2026-10-20）

## 实现范围

已将 authorization-server 原有 6 处显式 `FOR UPDATE` 改为普通快照读取和版本/状态条件更新。MyBatis-Plus 全局注册 `OptimisticLockerInnerInterceptor`，`User.version` 已标注 `@Version`；实体更新继续复用该能力，自定义 SQL 则显式表达 CAS 条件，避免依赖插件无法识别的参数形态。

乐观 UPDATE 仍由数据库在事务期间持有自然写锁。此次移除额外锁定读取，不承诺数据库完全无锁。Redis Lua、执行登记和现有分布式锁继续承担原子准入、租约与外部协调，数据库负责最终条件写入、唯一键及同库原子提交。

## 六处处理

| 原入口 | 已实现的并发协议 |
| --- | --- |
| UserMapper.selectActiveRecoverySubjectForUpdate | 普通可信快照读取，Java 严格比较邮箱、启动版本和验证状态，再执行 tenant/id/version/active/verified 条件改密；资料版本及独立凭据世代同条递增 |
| PublicAccountOperationMapper.selectForUpdate | 普通读取固定证明，execution_version/status CAS 成功后才调用 mutation；advance、业务变更、finish 同事务，失败全部回滚；竞争失败者在 READ_COMMITTED 下读取同绑定已完成结果 |
| OssStorageConfigMapper.lockConfiguration | `claimVersion` 读取原版本后 version CAS+1；原快照用于命令校验，后续 save 复用已取得的下一版本，delete 按下一版本删除；关联检查、任务登记或保存同事务 |
| OssPublicationTargetMapper.lockManagedTarget | `claimManagedTarget` 通过目标 version CAS+1 仲裁目标、挂载及租户范围修改；管理保存复用该版本并递增 revision，租户初始化/注销共用同入口，失败整体回滚 |
| OssStorageCheckTaskMapper.lockNextCheck | 普通候选扫描，先竞争配置版本，再复验同配置其他有效 RUNNING 任务；start/reject 限制原 fencing、状态及到期租约；只有成功领取者执行外部操作 |
| TenantInfoMapper.lockByTenantId | 租户目录新增 upload_init_version，初始化前 CAS+1，取得版本、查找/创建会话在同一 READ_COMMITTED 事务，首次创建不存在会话时也有仲裁依据 |

用户忘记密码、管理重置密码及已登录自助改密构造更新实体时补齐可信 `version`，让既有乐观锁插件能够识别版本。旧证明发生冲突直接拒绝，不读取最新版本升级旧证明，不无限重试。

## 版本与事务约定

配置和目标的 claim 返回原快照，数据库在当前事务内已取得 version+1。管理命令与原版本比较，保存使用已取得的版本，不能再重复加一；仅协调关系或桶任务时仍消耗一次并发版本，业务 revision 保持原语义。CAS 冲突或耗尽拒绝并要求刷新/重试整个操作。所有调用方都必须通过同一版本入口，同事务内失败回滚版本与业务变更。

配置任务需同时保护 task 和 config：不同任务各自的 fencing 不能单独保证同配置互斥。配置 CAS 与 READ_COMMITTED 下的领取后复验共同保证最多一个有效任务；完成回调继续检查任务状态、owner、fencing 和有效租约。供应商调用保持在短事务外。

上传初始化仍保留原有租户级粒度，没有引入新的续传意图唯一键。`scripts/sql/v2/{mysql,postgresql}/0005-upload-initialization-version.sql` 是新增结构前置条件，已登记 manifest；目标环境未执行。所有实例应统一升级协调协议，不能混跑新旧实例。版本列默认0、非空、BIGINT，中文注释双库同步。未来缩小上传初始化粒度属于独立优化。

渠道相关应用写路径须遵守版本递增契约。绕过应用直接改库而不递增 version 的操作不受该乐观协议保护，运维变更必须遵守同一契约。Redis 登记不等于数据库提交，也不等于撤销完成。

## 验证边界

使用隔离真实 MySQL 8.4.11 / PostgreSQL 17.6 验证生产 Mapper、版本竞争、保存/删除及回滚；公开账号矩阵继续覆盖并发一次成功、同绑定幂等、同库回滚与撤销待办。新增 OSS 双库测试覆盖目标竞争、同配置不同任务竞争、fencing 迟到、租户目录首次占位和迁移列元数据。具体本轮结果见 [verification](public-registration-security/verification.md)。

本地测试不构成目标数据库迁移、全项目 PostgreSQL 兼容或上线验收。分支 `feat/public-registration-security`、HEAD `7940abd`；保留共享工作区，不提交、推送、部署或修改 Nacos。


## 逻辑删除配置收敛

相关用户查询和改密已转为 ExplicitTenantUserMapper 原生 BaseMapper/Wrapper。框架依据 User.@TableLogic 和 bootstrap-mybatis.yaml 的 0/1 生成删除条件，业务 SQL 不重复写入删除值。显式租户通过专用同表映射隔离普通 User 的 Mapper 注册；原版本 CAS、状态及凭据世代范围仍显式保留。双库删除列测试基线相应改为数值 SMALLINT；完整 PostgreSQL 目标结构仍需另行确认。

## 联合主键边界、用户 SQL 审计与注销互斥（2026-10-20）

`PublicAccountOperationMapper` 和 `PublicPasswordResetRevocationMapper` 均不继承 `BaseMapper`，只暴露完整联合键保留、快照读取和状态 CAS；跨租户扫描仅保留给撤销系统维护入口。新增架构守卫防止后续把联合主键表误降级为单主键通用 CRUD。

生产代码中直接访问 `sys_users` 的自定义 SQL 仅三处。`UserMapper.countByTenantIdAndUsername` 显式绑定租户并有意包含逻辑删除记录，用于历史账号名不可复用的保留名检查；最终防并发重用仍必须依赖目标库租户用户名唯一索引，且该索引必须包含已删除记录，不能只依赖先查后插。`UserRoleRelationMapper.xml` 的三个用户查询都过滤 `u.is_delete=0`；前两条依赖框架隐式租户边界，第三条显式校验租户。`TenantCacheEvictionService` 的原生 JDBC 清理读取包含已删除用户，是注销前失效缓存的保守清理，不是业务可见查询。本轮不做无关 XML 批量改写。

OSS 配置新增引用、桶检查、保存和删除均先经配置版本 claim；发布目标编辑、租户初始化和注销先经目标版本 claim；上传初始化与租户注销现也共用租户目录版本 CAS。冲突时管理命令要求刷新后重做，桶任务由状态/fencing/租约 CAS 排除迟到写，密码重置旧版本证明直接失效，上传和注销事务整体回滚后由调用方重试。该修复未改变目标库结构。
