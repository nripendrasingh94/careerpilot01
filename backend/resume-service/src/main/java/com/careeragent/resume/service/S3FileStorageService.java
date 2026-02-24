package com.careeragent.resume.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.net.URL;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3FileStorageService {

    private final S3Client s3Client;

    @Value("${aws.s3.bucket}")
    private String bucketName;

    @Value("${aws.s3.region}")
    private String region;

    @Value("${aws.s3.presigned-url-expiration:3600}")
    private int presignedUrlExpiration;

    public String uploadFile(MultipartFile file, UUID userId, UUID tenantId) {
        String key = generateS3Key(file.getOriginalFilename(), userId, tenantId);
        
        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .contentType(file.getContentType())
                    .metadata(java.util.Map.of(
                            "userId", userId.toString(),
                            "tenantId", tenantId.toString(),
                            "originalFilename", file.getOriginalFilename()
                    ))
                    .serverSideEncryption(ServerSideEncryption.AES256)
                    .build();

            s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
            
            log.info("File uploaded successfully: {} for user: {}", key, userId);
            return key;
        } catch (IOException e) {
            log.error("Failed to upload file to S3", e);
            throw new RuntimeException("Failed to upload file", e);
        }
    }

    public void deleteFile(String key) {
        try {
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
            log.info("File deleted from S3: {}", key);
        } catch (Exception e) {
            log.error("Failed to delete file from S3: {}", key, e);
            throw new RuntimeException("Failed to delete file", e);
        }
    }

    public URL getPresignedUrl(String key) {
        try {
            // Generate a simple public URL instead of presigned URL for now
            // To implement presigned URLs, you'd need to add S3Presigner dependency
            return new URL(getPublicUrl(key));
        } catch (Exception e) {
            log.error("Failed to generate URL for: {}", key, e);
            throw new RuntimeException("Failed to generate download URL", e);
        }
    }

    public byte[] downloadFile(String key) {
        try {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            return s3Client.getObject(getObjectRequest).readAllBytes();
        } catch (Exception e) {
            log.error("Failed to download file from S3: {}", key, e);
            throw new RuntimeException("Failed to download file", e);
        }
    }

    private String generateS3Key(String originalFilename, UUID userId, UUID tenantId) {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String extension = getFileExtension(originalFilename);
        return String.format("resumes/%s/%s/%s_%s.%s", 
                tenantId, userId, timestamp, UUID.randomUUID(), extension);
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "pdf";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    public String getPublicUrl(String key) {
        return String.format("https://%s.s3.%s.amazonaws.com/%s", bucketName, region, key);
    }
}
