package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import com.github.sparkzxl.oss.client.CustomMinioClient;
import com.github.sparkzxl.oss.client.MinioOssClient;
import com.github.sparkzxl.oss.client.RustfsOssClient;
import com.github.sparkzxl.oss.properties.Configuration;
import io.minio.BucketExistsArgs;
import io.minio.GetBucketPolicyArgs;
import io.minio.MakeBucketArgs;
import io.minio.errors.ErrorResponseException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckResult;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketInspection;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentials;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

/**
 * 固定配置的RustFS/MinIO桶管理适配；所有临时客户端在本次检查结束后关闭。
 *
 * @author zhouxinlei
 * @see OssBucketInspection
 * @since 2026-10-07
 */
@Component
@RequiredArgsConstructor
public class S3OssBucketInspection implements OssBucketInspection {

    private final ApolloOssProperties properties;

    private final OssSealedCredentialStore credentialStore;

    /**
     * {@inheritDoc}
     */
    @Override
    public OssBucketCheckResult inspect(OssStorageDefinition definition, String operationType) {
        if (OssStorageCheckOperationEnum.GRANT_SERVICE_ACCOUNT.getCode().equals(operationType)) {
            return result(
                    OssStorageCapabilityEnum.UNSUPPORTED.getCode(),
                    OssStorageCapabilityEnum.UNSUPPORTED.getCode(),
                    false,
                    false,
                    false,
                    OssServiceAccountCapabilityEnum.SUPPLIER_ADMIN_API_NOT_INTEGRATED.getCode());
        }
        if (!Arrays.asList(
                        OssStorageCheckOperationEnum.CONNECT.getCode(),
                        OssStorageCheckOperationEnum.VERIFY_BUCKET.getCode(),
                        OssStorageCheckOperationEnum.CREATE_BUCKET.getCode())
                .contains(operationType)) {
            throw new IllegalArgumentException("检查操作非法");
        }
        OssStoragePolicy.validate(definition);
        if (!Arrays.asList("rustfs", "minio").contains(definition.getClientType())) {
            return result(
                    OssStorageCapabilityEnum.UNSUPPORTED.getCode(),
                    OssStorageCapabilityEnum.UNSUPPORTED.getCode(),
                    false,
                    false,
                    false,
                    OssErrorCodeEnum.PROVIDER_NOT_INTEGRATED.getCode());
        }
        try {
            Configuration configuration = configuration(definition);
            return "rustfs".equals(definition.getClientType())
                    ? rustfs(configuration, operationType)
                    : minio(configuration, operationType);
        } catch (Exception ignored) {
            // 不返回S3响应、请求签名、凭据路径或错误正文。
            return result(
                    OssStorageCheckStatusEnum.FAILED.getCode(),
                    OssStorageCapabilityEnum.UNKNOWN.getCode(),
                    false,
                    false,
                    false,
                    OssErrorCodeEnum.PROVIDER_CHECK_FAILED.getCode());
        }
    }

    private Configuration configuration(OssStorageDefinition value) {
        OssCredentials credentials = credentialStore.read(value.getSecretRef());
        Configuration configuration = new Configuration();
        configuration.setClientId(value.getClientId());
        configuration.setClientType(value.getClientType());
        configuration.setEndpoint(value.getEndpoint());
        configuration.setRegion(value.getRegion());
        configuration.setDomain(value.getDomain());
        configuration.setBucketName(value.getBucketName());
        configuration.setObjectPrefix(value.getObjectPrefix());
        configuration.setRevision(value.getRevision());
        configuration.setLocationRevision(value.getLocationRevision());
        configuration.setAccessKey(credentials.getAccessKey());
        configuration.setSecretKey(credentials.getSecretKey());
        return configuration;
    }

    private OssBucketCheckResult rustfs(Configuration configuration, String operation) {
        try (RustfsOssClient owner = new RustfsOssClient(configuration)) {
            S3Client client = owner.getClient().getClient();
            String bucket = configuration.getBucketName();
            boolean exists;
            try {
                client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
                exists = true;
            } catch (S3Exception error) {
                if (error.statusCode() != 404) {
                    throw error;
                }
                exists = false;
            }
            boolean created = false;
            if (!exists && OssStorageCheckOperationEnum.CREATE_BUCKET.getCode().equals(operation)) {
                client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
                exists = true;
                created = true;
            }
            if (!exists) {
                return result(
                        OssStorageCheckStatusEnum.FAILED.getCode(),
                        OssStorageCapabilityEnum.SUPPORTED.getCode(),
                        false,
                        false,
                        false,
                        OssErrorCodeEnum.BUCKET_NOT_FOUND.getCode());
            }
            if (OssStorageCheckOperationEnum.CONNECT.getCode().equals(operation)) {
                return result(
                        OssStorageCheckStatusEnum.SUCCEEDED.getCode(),
                        OssStorageCapabilityEnum.SUPPORTED.getCode(),
                        true,
                        false,
                        false,
                        null);
            }
            String policy;
            try {
                policy =
                        client.getBucketPolicy(
                                        GetBucketPolicyRequest.builder().bucket(bucket).build())
                                .policy();
            } catch (S3Exception error) {
                if (error.awsErrorDetails() != null
                        && "NoSuchBucketPolicy".equals(error.awsErrorDetails().errorCode())) {
                    policy = null;
                } else {
                    throw error;
                }
            }
            if (!OssBucketPolicyVerifier.hasNoAnonymousAllow(policy)) {
                return result(
                        OssStorageCheckStatusEnum.FAILED.getCode(),
                        OssStorageCapabilityEnum.SUPPORTED.getCode(),
                        true,
                        false,
                        created,
                        OssErrorCodeEnum.PUBLIC_OR_UNVERIFIABLE_BUCKET_POLICY.getCode());
            }
            try {
                GetBucketAclResponse acl =
                        client.getBucketAcl(GetBucketAclRequest.builder().bucket(bucket).build());
                if (acl.owner() == null
                        || acl.owner().id() == null
                        || acl.owner().id().isEmpty()
                        || acl.grants().isEmpty()) {
                    return result(
                            OssStorageCheckStatusEnum.FAILED.getCode(),
                            OssStorageCapabilityEnum.UNKNOWN.getCode(),
                            true,
                            false,
                            created,
                            OssErrorCodeEnum.BUCKET_ACL_UNVERIFIABLE.getCode());
                }
                for (Grant grant : acl.grants()) {
                    Grantee grantee = grant.grantee();
                    if (grantee == null
                            || grantee.type() == null
                            || grantee.type() == Type.UNKNOWN_TO_SDK_VERSION
                            || grantee.type() == Type.GROUP) {
                        return result(
                                OssStorageCheckStatusEnum.FAILED.getCode(),
                                OssStorageCapabilityEnum.SUPPORTED.getCode(),
                                true,
                                false,
                                created,
                                OssErrorCodeEnum.PUBLIC_OR_UNVERIFIABLE_BUCKET_ACL.getCode());
                    }
                }
            } catch (S3Exception error) {
                if (error.statusCode() == 501
                        || (error.awsErrorDetails() != null
                        && "NotImplemented".equals(error.awsErrorDetails().errorCode()))) {
                    return result(
                            OssStorageCheckStatusEnum.FAILED.getCode(),
                            OssStorageCapabilityEnum.UNKNOWN.getCode(),
                            true,
                            false,
                            created,
                            OssErrorCodeEnum.BUCKET_ACL_CHECK_UNSUPPORTED.getCode());
                }
                throw error;
            }
            return result(
                    OssStorageCheckStatusEnum.SUCCEEDED.getCode(),
                    OssStorageCapabilityEnum.SUPPORTED.getCode(),
                    true,
                    true,
                    created,
                    null);
        }
    }

    private OssBucketCheckResult minio(Configuration configuration, String operation)
            throws Exception {
        try (MinioOssClient owner = new MinioOssClient(configuration)) {
            CustomMinioClient client = owner.getClient();
            String bucket = configuration.getBucketName();
            boolean exists =
                    client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())
                            .get(20, TimeUnit.SECONDS);
            boolean created = false;
            if (!exists && OssStorageCheckOperationEnum.CREATE_BUCKET.getCode().equals(operation)) {
                client.makeBucket(
                                MakeBucketArgs.builder()
                                        .bucket(bucket)
                                        .region(configuration.getRegion())
                                        .build())
                        .get(20, TimeUnit.SECONDS);
                exists =
                        client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())
                                .get(20, TimeUnit.SECONDS);
                created = exists;
            }
            if (!exists) {
                return result(
                        OssStorageCheckStatusEnum.FAILED.getCode(),
                        OssStorageCapabilityEnum.SUPPORTED.getCode(),
                        false,
                        false,
                        false,
                        OssErrorCodeEnum.BUCKET_NOT_FOUND.getCode());
            }
            if (OssStorageCheckOperationEnum.CONNECT.getCode().equals(operation)) {
                return result(
                        OssStorageCheckStatusEnum.SUCCEEDED.getCode(),
                        OssStorageCapabilityEnum.SUPPORTED.getCode(),
                        true,
                        false,
                        false,
                        null);
            }
            String policy;
            try {
                policy =
                        client.getBucketPolicy(GetBucketPolicyArgs.builder().bucket(bucket).build())
                                .get(20, TimeUnit.SECONDS);
            } catch (ExecutionException error) {
                if (error.getCause() instanceof ErrorResponseException
                        && "NoSuchBucketPolicy"
                        .equals(
                                ((ErrorResponseException) error.getCause())
                                        .errorResponse()
                                        .code())) {
                    policy = null;
                } else {
                    throw error;
                }
            }
            boolean privateBucket = OssBucketPolicyVerifier.hasNoAnonymousAllow(policy);
            return result(
                    privateBucket
                            ? OssStorageCheckStatusEnum.SUCCEEDED.getCode()
                            : OssStorageCheckStatusEnum.FAILED.getCode(),
                    OssStorageCapabilityEnum.SUPPORTED.getCode(),
                    true,
                    privateBucket,
                    created,
                    privateBucket
                            ? null
                            : OssErrorCodeEnum.PUBLIC_OR_UNVERIFIABLE_BUCKET_POLICY.getCode());
        }
    }

    private static OssBucketCheckResult result(
            String status,
            String capability,
            boolean exists,
            boolean privateBucket,
            boolean created,
            String error) {
        return new OssBucketCheckResult(
                status,
                capability,
                exists,
                privateBucket,
                created,
                OssServiceAccountCapabilityEnum.SUPPLIER_ADMIN_API_NOT_INTEGRATED.getCode(),
                error);
    }
}
