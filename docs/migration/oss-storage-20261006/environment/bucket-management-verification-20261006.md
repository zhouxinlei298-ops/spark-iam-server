# 桶管理与本地根密钥验证（2026-10-06）

## 已实现

- User Center 新增受控桶任务入口，仍落在 `/admin/platform/oss-storage-config` 下，操作为 CONNECT、VERIFY_BUCKET、CREATE_BUCKET、GRANT_SERVICE_ACCOUNT。请求只接受配置ID、期望配置版本及操作类型，不接受桶、Endpoint、对象键或凭据。
- 检查任务复用已建 `sys_oss_storage_check_task`，由事务入队；worker 领取数据库中的固定配置快照，在事务外访问供应商。结果绑定配置revision，当前版本变化后旧结果失效。
- 数据库租约、防护令牌、过期任务恢复及同配置串行领取已实现；过期/替换租约不能确认结果。配置有待执行/在途检查时，禁止删除或更改存储位置。
- CONNECT 只证明当前账号可访问固定桶。VERIFY_BUCKET 读取策略和ACL；任何匿名Allow、无法识别的策略或公开ACL均不能通过。RustFS采用S3策略及ACL检查；MinIO按其桶策略权限模型检查。未知/不支持的权限能力明确失败，不以连接成功代替私有桶验证。
- CREATE_BUCKET 只创建固定配置中的桶。已有桶只执行私有权限检查，不设置公开策略、ACL，不删除桶。远端创建后确认失败，可在任务租约恢复时通过存在性检查重新验证；真实恢复及创建未验收。
- 新启用的用途绑定要求当前配置版本有最新成功的私有桶检查。旧版本、待执行、失败或非私有结果均拒绝启用；关闭绑定不检查此门禁，也不破坏历史读取。
- Web 新增桶检查面板和结果刷新，明确显示检查版本及是否失效。桶任务调度须显式设置 `apollo.oss.bucket-check.enabled=true`；本轮没有开启调度，没有写入真实配置或检查任务。

## 供应商边界

RustFS/MinIO 的数据面检查及固定桶创建适配已实现。Aliyun 桶管理适配未接入当前 Center 依赖，返回 PROVIDER_NOT_INTEGRATED，不能退回其他供应商。

服务账号开通的管理API尚未集成，GRANT_SERVICE_ACCOUNT 返回 UNSUPPORTED / SUPPLIER_ADMIN_API_NOT_INTEGRATED。该结论表示当前适配器的边界，不意味着供应商没有管理能力。未调用管理API、创建账号或修改账号权限，不能用公开桶策略冒充最小权限授权。实际供应商管理入口、版本及受控管理账号仍需核对。

## 凭据方案决定

用户选择保持现有 AES-GCM 密文文件和 sealed 引用方案，不接入数据保护服务。OSS专用根密钥已按授权生成于 User Center 的 `secret/oss-sealing.key`：32随机字节的Base64表示，文件0600、目录0700；未输出内容，Git忽略，构建白名单不包含它。

三个业务服务支持部署侧 `apollo.oss.runtime.sealing-key-file`；显式 `APOLLO_OSS_SEALING_KEY` 优先，缺失才读取文件，注入无效时不能回退文件。Root KEK/文件路径不进入 Nacos 发布快照。User Center local 添加受控路径和 LOCAL_TEST 服务账号别名；默认相对进程工作目录，其他启动目录需用 APOLLO_OSS_SECRET_ROOT 指向 Center secret 绝对路径。没有为 file/dataflow 创建 local profile，也没有向它们复制真实密钥。

## 已验证与证据边界

| 项目 | 结果 | 边界 |
| --- | --- | --- |
| User Center | 81项测试及独立反应堆编译通过 | 覆盖权限/版本门禁、策略保守判定、worker固定快照、数据库防护令牌SQL、文件密钥拒绝条件、管理及架构/旧分片/缓存回归；不替代真实事务竞争 |
| apollo-file | 6项消费端/密钥文件测试及独立编译通过 | 没有启动实际进程或监听真实Nacos |
| apollo-dataflow | 6项消费端/密钥文件测试及独立编译通过 | 同上，不增加local profile |
| Web | 类型、生产构建、AntDV语义、组件命名、新增源码ESLint通过 | 没有真实登录或触发管理写入，不能标为浏览器验收 |
| RustFS两个已建桶 | CONNECT和VERIFY_BUCKET各通过，共4项真实只读检查 | HEAD、策略、ACL读取，无对象上传、桶创建、策略/ACL/账号变化；不证明最小权限或完整应用链路 |

真实只读证据：[rustfs-bucket-readonly-20261006.json](rustfs-bucket-readonly-20261006.json)。一次性只读复验入口由 Python 调用 Java 执行器完成，检查通过后执行脚本已删除，不进入提交。日志及命令摘要见 [本轮摘要](bucket-management-test-summary-20261006.txt)。SDK 本轮未改动，之前两套各36项及真实双桶文件验收证据继续保留。

复验时先编译 Center 并使用隔离SDK依赖，再由一次性脚本调用只读 Java 执行器；脚本只读取两个指定RustFS桶，原始SDK输出不回显，证据仅输出脱敏状态。该脚本属于测试执行资产，验证后删除。不要把它改成创建、授权或清理脚本后沿用只读授权。

## 尚需验收

真实检查任务提交/租约竞争、桶创建及断点恢复、供应商账号最小权限、Nacos首次发布及三服务/多实例、浏览器管理操作仍未验收。O4附件/会话/缓存及非HTTP入口改造、旧记录回填依据与O5/O6故障验收继续保留。没有执行数据库迁移、数据库写入、Nacos写入、依赖安装/发布、提交或推送。O3/O3b仍未全部完成，审计归档启动门禁不满足。
