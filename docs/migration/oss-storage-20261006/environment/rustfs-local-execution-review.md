# 本机RustFS环境验收执行稿

2026-10-06；仅准备方案，尚未执行任何桶或对象写操作。

## 已核实的只读结果

- 数据平面凭据来源：本机`secret/oss-config.key`，仅通过`file:LOCAL_TEST`别名解析，文件权限0600；不复制密钥、不写入Nacos或业务响应。
- 目标：`http://127.0.0.1:9000`，S3 Path-Style，区域`us-east-1`。
- Sparkzxl原生RustFS客户端成功执行ListBuckets，结果中没有`test-bucket`；HeadBucket返回404，供应商错误码`NoSuchBucket`。
- `test-bucket`尚不存在，不能进行真实文件落点验收。此结果不能用Mock或构建通过代替。
- SDK只读探测记录：`/private/tmp/oss-readonly-probe/spark-result.txt`。Phoenix独立探测结果另记，未完成时不合并两套证据。
- 文件当前已被用户暂存且尚未进入HEAD。忽略规则不撤销暂存；提交前须排除此凭据文件，本任务未改变用户索引。

## 请求执行的范围（待授权）

1. 创建`test-bucket`和第二个验收桶（建议`test-bucket-secondary`，须由用户确认名称）；区域`us-east-1`，使用S3 CreateBucket，不设置公开桶策略或公开ACL。
2. 只读核验两个桶存在、匿名访问被拒绝及桶策略；服务账号最低权限与供应商账号开通能力分别核查，不把桶公开策略视为账号授权。
3. 在两个桶内仅使用`oss-acceptance/20261006/<独立运行标识>/`前缀执行以下对象操作：PutObject、HeadObject、GetObject、预签名读取、CreateMultipartUpload、UploadPart、ListParts、CompleteMultipartUpload和AbortMultipartUpload。
4. 两套SDK独立使用不同clientId、不同前缀；并发验证对象实际位置、完整字节SHA-256、Range、分片编号与总大小、签名到期、失败后原文件保留、刷新前后在途目标。
5. 测试清理仅删除此次运行登记的对象及分片uploadId，不删除桶、不删除其他前缀，不配置生命周期或更改既有策略。

## 管理与数据平面边界

所给文件被用户定义为服务账号凭据；账号是否具备桶创建及最小权限尚未验收。如果创建桶需管理账号，应由用户在供应商控制台创建，或另提供仅供一次性管理操作的本机凭据来源。管理账号不进入运行目录，也不分发给三个消费服务。RustFS账号自动开通能力尚未实现，明确返回UNSUPPORTED/人工预授权边界；SDK的CreateBucket支持不能代替账号开通证据。

## 回退及证据

失败时取消本次uploadId，删除本次测试清单中的对象，保留桶与原业务数据。清理失败记录确切Bucket/对象键/uploadId（不含密钥或签名URL），提供可恢复清理步骤。若无需保留新桶，由用户另行确认空桶删除；不自动执行。每套SDK分别报告真实请求结果、对象落点、内容摘要、权限/异常测试与尚未覆盖的多实例条件。

本稿未授权Nacos发布、数据库迁移或审计归档。Nacos发布须另提供具体namespace/group/DataId旧新版本差异和回退稿。
