# RustFS 两套 SDK 真实验收记录

2026-10-06，用户确认两个桶已建立，并授权仅在 `oss-acceptance/20261006/<运行标识>/` 内上传、下载、分片合并、取消及清理登记对象。地址 http://127.0.0.1:9000，凭据从本地受限文件解析，不记录凭据或签名 URL。

Sparkzxl 与 Phoenix 分别使用当前编译源码，在两个桶逐一执行：固定 handle 上传、HEAD 大小验证、下载逐字节验证、60 秒签名 URL 实际读取、另一桶同键不存在验证；真实两分片（5 MiB + 1 KiB），先上传第 2 片，缺片合并拒绝，再补第 1 片，handle 校验与完成、完整内容回读；另建会话执行取消，供应商 listParts 返回 404。每轮仅清理登记对象，HEAD 确认对象不存在。两套程序均退出 0。

验收发现并修复两套 CustomRustfsClient 的签名有效期误用天单位，改为秒；删除完整预签名 URL 日志。两套模块独立离线构建通过。

## 安全结果日志

### spark

```text
BUCKET_ORDINARY=test-bucket; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/fe2fa55f-4f28-40de-b6d0-02c71e0c5458/
BUCKET_ORDINARY=test-bucket-secondary; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket-secondary; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket-secondary; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/fe2fa55f-4f28-40de-b6d0-02c71e0c5458/
```

### phoenix

```text
BUCKET_ORDINARY=test-bucket; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/2b8c5ef1-2fdb-4669-85b9-668dd84948a5/
BUCKET_ORDINARY=test-bucket-secondary; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket-secondary; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket-secondary; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/2b8c5ef1-2fdb-4669-85b9-668dd84948a5/
```

## 证据边界

本次桶间验证为顺序执行，不代表并发、轮换、在途代际、应用 HTTP 链路或多实例验收。分片上传请求由原生 S3 客户端传输，列表、校验合并、回读与取消使用 SDK handle/执行器；尚未验证应用分片会话和浏览器续传。未修改桶策略、ACL 或生命周期，也未改 Nacos 或执行 SQL。匿名读取和 Range 验收仍待补充。
