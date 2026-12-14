package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
public class StorageService {

    private final S3Client s3Client;
    private final String bucket;

    public StorageService(S3Client s3Client, AppProperties props) {
        this.s3Client = s3Client;
        this.bucket = props.getS3().getBucket();
    }

    public StoredObject uploadEvidence(WorkspaceScope scope,
                                       String sandboxSessionId,
                                       String category,
                                       MultipartFile file,
                                       String expectedClientSha256) {
        try {
            byte[] bytes = file.getBytes();
            String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
            String filename = sanitizeFilename(file.getOriginalFilename());
            return uploadBytes(scope, sandboxSessionId, category, filename, contentType, bytes, expectedClientSha256);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read uploaded evidence bytes", e);
        }
    }

    public StoredObject uploadBytes(WorkspaceScope scope,
                                    String sandboxSessionId,
                                    String category,
                                    String filename,
                                    String contentType,
                                    byte[] bytes,
                                    String expectedClientSha256) {
        String serverSha256 = HashUtils.sha256Hex(bytes);
        if (expectedClientSha256 != null && !expectedClientSha256.isBlank()
                && !serverSha256.equalsIgnoreCase(expectedClientSha256.trim())) {
            throw new IllegalArgumentException(
                    "Evidence SHA-256 mismatch: client=" + expectedClientSha256 + ", server=" + serverSha256);
        }

        String prefix = scope == WorkspaceScope.SANDBOX
                ? "sandbox/" + sandboxSessionId + "/" + category + "/"
                : "prod/" + category + "/";
        String key = prefix + UUID.randomUUID() + "-" + sanitizeFilename(filename);

        ensureBucketExists();
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(contentType)
                        .metadata(java.util.Map.of("sha256", serverSha256, "scope", scope.name()))
                        .build(),
                RequestBody.fromBytes(bytes)
        );
        return new StoredObject(key, serverSha256, bytes.length);
    }

    public void deleteSandboxPrefix(String sandboxSessionId) {
        String prefix = "sandbox/" + sandboxSessionId + "/";
        try {
            ListObjectsV2Response list = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                    .bucket(bucket)
                    .prefix(prefix)
                    .build());
            if (list.hasContents() && !list.contents().isEmpty()) {
                List<ObjectIdentifier> toDelete = list.contents().stream()
                        .map(obj -> ObjectIdentifier.builder().key(obj.key()).build())
                        .toList();
                s3Client.deleteObjects(DeleteObjectsRequest.builder()
                        .bucket(bucket)
                        .delete(Delete.builder().objects(toDelete).build())
                        .build());
            }
        } catch (S3Exception ignored) {
            // If bucket does not exist yet during cleanup, ignore gracefully
        }
    }

    private void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (NoSuchBucketException e) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            } else {
                throw e;
            }
        }
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "evidence.bin";
        }
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public record StoredObject(String objectKey, String sha256, long sizeBytes) {}
}
