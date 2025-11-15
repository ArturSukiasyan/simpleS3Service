package org.example.s3service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.s3service.config.AwsS3Properties;
import org.example.s3service.dto.FileMetadata;
import org.example.s3service.dto.PresignedUrlResponse;
import org.example.s3service.exception.S3OperationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final AwsS3Properties s3Properties;

    /**
     * Upload a file to S3
     */
    public FileMetadata uploadFile(MultipartFile file) {
        return uploadFile(file, null);
    }

    /**
     * Upload a file to S3 with custom key
     */
    public FileMetadata uploadFile(MultipartFile file, String customKey) {
        try {
            String key = customKey != null ? customKey : file.getOriginalFilename();

            log.info("Uploading file: {} to bucket: {}", key, s3Properties.getBucketName());

            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .contentType(file.getContentType())
                    .contentLength(file.getSize())
                    .build();

            s3Client.putObject(putObjectRequest, RequestBody.fromBytes(file.getBytes()));

            log.info("Successfully uploaded file: {}", key);

            return FileMetadata.builder()
                    .key(key)
                    .fileName(file.getOriginalFilename())
                    .contentType(file.getContentType())
                    .size(file.getSize())
                    .build();

        } catch (IOException e) {
            log.error("Error reading file: {}", file.getOriginalFilename(), e);
            throw new S3OperationException("Failed to read file: " + e.getMessage(), e);
        } catch (S3Exception e) {
            log.error("S3 error uploading file: {}", file.getOriginalFilename(), e);
            throw new S3OperationException("Failed to upload file to S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Download a file from S3
     */
    public ResponseInputStream<GetObjectResponse> downloadFile(String key) {
        try {
            log.info("Downloading file: {} from bucket: {}", key, s3Properties.getBucketName());

            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .build();

            return s3Client.getObject(getObjectRequest);

        } catch (NoSuchKeyException e) {
            log.error("File not found: {}", key, e);
            throw new S3OperationException("File not found: " + key, e);
        } catch (S3Exception e) {
            log.error("S3 error downloading file: {}", key, e);
            throw new S3OperationException("Failed to download file from S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Delete a file from S3
     */
    public void deleteFile(String key) {
        try {
            log.info("Deleting file: {} from bucket: {}", key, s3Properties.getBucketName());

            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);

            log.info("Successfully deleted file: {}", key);

        } catch (S3Exception e) {
            log.error("S3 error deleting file: {}", key, e);
            throw new S3OperationException("Failed to delete file from S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Generate presigned URL for downloading a file
     */
    public PresignedUrlResponse generatePresignedDownloadUrl(String key) {
        return generatePresignedDownloadUrl(key, s3Properties.getPresignedUrlExpiration());
    }

    /**
     * Generate presigned URL for downloading a file with custom expiration
     */
    public PresignedUrlResponse generatePresignedDownloadUrl(String key, Integer expirationMinutes) {
        try {
            log.info("Generating presigned download URL for: {}", key);

            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .build();

            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(expirationMinutes))
                    .getObjectRequest(getObjectRequest)
                    .build();

            String url = s3Presigner.presignGetObject(presignRequest).url().toString();

            log.info("Generated presigned download URL for: {}", key);

            return PresignedUrlResponse.builder()
                    .url(url)
                    .key(key)
                    .expiresInMinutes(expirationMinutes)
                    .build();

        } catch (S3Exception e) {
            log.error("S3 error generating presigned URL for: {}", key, e);
            throw new S3OperationException("Failed to generate presigned URL: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Generate presigned URL for uploading a file
     */
    public PresignedUrlResponse generatePresignedUploadUrl(String key, String contentType) {
        return generatePresignedUploadUrl(key, contentType, s3Properties.getPresignedUrlExpiration());
    }

    /**
     * Generate presigned URL for uploading a file with custom expiration
     */
    public PresignedUrlResponse generatePresignedUploadUrl(String key, String contentType, Integer expirationMinutes) {
        try {
            log.info("Generating presigned upload URL for: {}", key);

            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .contentType(contentType)
                    .build();

            PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(expirationMinutes))
                    .putObjectRequest(putObjectRequest)
                    .build();

            String url = s3Presigner.presignPutObject(presignRequest).url().toString();

            log.info("Generated presigned upload URL for: {}", key);

            return PresignedUrlResponse.builder()
                    .url(url)
                    .key(key)
                    .expiresInMinutes(expirationMinutes)
                    .build();

        } catch (S3Exception e) {
            log.error("S3 error generating presigned upload URL for: {}", key, e);
            throw new S3OperationException("Failed to generate presigned upload URL: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * List all files in the bucket
     */
    public List<FileMetadata> listFiles() {
        try {
            log.info("Listing files in bucket: {}", s3Properties.getBucketName());

            ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                    .bucket(s3Properties.getBucketName())
                    .build();

            ListObjectsV2Response listResponse = s3Client.listObjectsV2(listRequest);

            List<FileMetadata> files = new ArrayList<>();
            for (S3Object s3Object : listResponse.contents()) {
                files.add(FileMetadata.builder()
                        .key(s3Object.key())
                        .size(s3Object.size())
                        .lastModified(s3Object.lastModified())
                        .build());
            }

            log.info("Found {} files in bucket", files.size());

            return files;

        } catch (S3Exception e) {
            log.error("S3 error listing files", e);
            throw new S3OperationException("Failed to list files from S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Check if file exists in S3
     */
    public boolean fileExists(String key) {
        try {
            HeadObjectRequest headObjectRequest = HeadObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(key)
                    .build();

            s3Client.headObject(headObjectRequest);
            return true;

        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            log.error("S3 error checking file existence: {}", key, e);
            throw new S3OperationException("Failed to check file existence: " + e.awsErrorDetails().errorMessage(), e);
        }
    }
}
