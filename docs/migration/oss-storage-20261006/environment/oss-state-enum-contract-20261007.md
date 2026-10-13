# OSS持久化状态枚举契约

2026-10-07按用户要求，将Center OSS上传会话、桶检查及配置Mapper中的状态字面量统一到领域枚举。

## 契约所有权

枚举位于administration/platform/domain/model/oss。上传会话状态、对象清理状态、上传模式、附件位置确认状态、桶检查任务状态、桶操作类型、供应商能力、服务账号能力、发布任务状态、用途绑定作用域、发布租户范围及受控错误码分别声明契约。上传失败、清理失败与桶任务失败属于不同状态类型，不因字符串同为FAILED合并状态机。

枚举具有显式code字段，Java枚举名称重命名不应改变持久化编码。getCode返回既有字符串；fromCode拒绝空值和未知编码。数据库字段及HTTP接口仍保留原字符串，不修改数据库结构，不要求重新执行迁移。

## Mapper和Java接入

- OssUploadSessionMapper.xml、OssStorageCheckTaskMapper.xml、OssStorageConfigMapper.xml的固定状态、模式、桶操作和错误码，使用MyBatis bind引用枚举code，再以参数绑定传入SQL，不使用字符串插值。
- 上传会话claimSession/checkpointLease的动态状态参数为OssUploadSessionStatusEnum，XML通过status.code绑定。
- 桶任务登记的操作参数、任务完成的状态和能力参数使用对应枚举，XML通过code属性绑定。应用与适配器边界将既有字符串显式解析为枚举。
- 业务判断、赋值及发布任务状态同步使用同一枚举；用途字典类型引用既有OssPurposeEnum.DICTIONARY_TYPE，启用标记按Boolean参数绑定。
- SQL按子句和SET字段展开，原租户、归属、版本、租约、防护令牌、清理终态保护条件保持原语义。

## 验证

Center OSS、文件、头像、页面资源相关回归132项通过（失败0、错误0），日志/private/tmp/oss-enum-contract-test.log。

测试实际解析Mapper XML，检查固定枚举参数、动态枚举code属性、字典类型与Boolean启用绑定；覆盖上传完成和清理的不同状态契约，确认保留旧持久化编码、CAS及归属条件。源码与XML检查未发现这三个Mapper继续内嵌状态字面量或SQL字符串插值。未连接真实数据库执行SQL。

本轮仅改Center；File、Dataflow维持暂缓，框架运行依赖与Nacos配置不修改。

## 中文描述

12 个 OSS 契约枚举增加 `description` 与 `getDescription()`，用于状态展示和诊断。数据库及 Mapper 仍使用原有 `code`；`fromCode` 的解析规则保持一致，无需数据库迁移。上传、清理、桶检查、发布失败分别描述为“上传失败”“清理失败”“桶检查失败”“发布失败”。用途名称继续由既有数据字典维护。

验证覆盖全部枚举描述非空且包含中文、全部编码往返解析，以及 Mapper 绑定契约。
