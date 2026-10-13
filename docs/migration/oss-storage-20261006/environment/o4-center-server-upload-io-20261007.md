# Center普通上传重复IO修复

用户指出ManagedOssFileStorage上传增加请求耗时及服务器压力。原普通上传先验证本地字节并PUT暂存对象，再调用直传complete，下载同一对象、再次落临时文件和解析、再PUT最终对象；本地验证结果被重复处理。

普通上传现在保持同一固定运行域：独立短事务创建会话，本地内容验证一次，验证回调直接PUT未签发上传地址的随机对象，单次HEAD核对对象大小，然后短事务登记附件与完成CAS。签名GET地址按需返回，稳定定位仍保存在记录中。普通路径不调用complete，不下载回读，不二次PUT，不发PUT签名。仍保留本地实际格式/长度验证及失败后的持久化清理责任。

直传与分片上传仍使用complete的实际对象回读和未签名最终对象晋升，因为收到的浏览器声明不等于可信字节，且已签PUT仍可能重放。此修复不开放未验证暂存对象。

ManagedOssServerUploadTest新增4项测试：有效内容仅一次PUT、一次HEAD、零下载与零PUT签名；恶意内容在OSS写入前拒绝；登记失败保留清理责任；HEAD字节数不符不登记附件。三组23项（新普通上传4、事务代理5、原Managed14）通过，日志/private/tmp/oss-center-transaction-api-test.log。最终扩大回归结果见后续记录。

未进行真实上传延迟、CPU/内存、磁盘或吞吐量测量。证据证明调用次数与失败控制，不能给出实际加速比例。远端调用仍同步；实际服务器资源边界和直传完成的异步处理仍需真实环境评估。未执行数据库写入或发布依赖。

最终扩大回归：Java8隔离缓存，`-pl authorization-server -am '-Dtest=*Oss*Test,*File*Test,*Avatar*Test,AuthPageAssetSecurityServiceTest' -Dsurefire.failIfNoSpecifiedTests=false test`，125项、失败0、错误0、BUILD SUCCESS。日志/private/tmp/oss-center-final-parallel-test.log。包含最终登记请求模型和普通上传HEAD次数断言。不是Center全量测试。

## 2026-10-07普通上传状态流简化

按“上传后必须返回前端文件地址”的要求保留readEnabled校验、稳定定位和签名GET地址。普通上传成功路径进一步收敛为：短事务写入SERVER意图；本地验证回调一次PUT到未签名随机对象；一次HEAD核对实际字节数；短事务插入附件并原子完成写入意图，然后生成短期地址。成功路径没有VERIFYING标记、租约领取、租约检查或直传complete回调；数据库操作为意图插入、附件插入、意图完成共3次，远端调用为一次PUT和一次HEAD（签名GET为本地签名）。

本地内容在PUT前拒绝时只关闭写入意图，不进入远端清理队列；只有回调可能已触发PUT后才保留清理责任。失败登记不覆盖仍持有有效清理租约的行；清理成功后SERVER意图同样结束为DONE，不再无限保持PENDING。queueIncomingCleanup和finishCleanup的边界由Mapper契约测试锁定。

定向回归27项通过（/private/tmp/oss-center-simplified-server-upload-test.log），扩大OSS/文件/头像/AuthPageAsset回归126项通过（/private/tmp/oss-center-simplified-expanded-test.log），均为零失败/错误。新增断言覆盖普通上传方法REQUIRES_NEW/READ_COMMITTED短事务、成功路径调用次数、本地拒绝不触OSS以及清理SQL租约条件。仍无真实延迟或吞吐量测量；直传/分片的回读晋升和并发控制保持不变。
