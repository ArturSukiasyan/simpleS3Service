package org.example.s3service;

import org.example.s3service.dto.FileMetadata;
import org.example.s3service.dto.PresignedUrlRequest;
import org.example.s3service.dto.PresignedUrlResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Instant;

/**
 * Utility class for test data generation and common test operations
 */
public class TestUtils {

    public static MockMultipartFile createMockTextFile(String filename, String content) {
        return new MockMultipartFile(
                "file",
                filename,
                "text/plain",
                content.getBytes()
        );
    }

    public static MockMultipartFile createMockBinaryFile(String filename, byte[] content) {
        return new MockMultipartFile(
                "file",
                filename,
                "application/octet-stream",
                content
        );
    }

    public static MockMultipartFile createMockImageFile(String filename, byte[] content) {
        return new MockMultipartFile(
                "file",
                filename,
                "image/jpeg",
                content
        );
    }

    public static FileMetadata createFileMetadata(String key, String fileName, String contentType, long size) {
        return FileMetadata.builder()
                .key(key)
                .fileName(fileName)
                .contentType(contentType)
                .size(size)
                .lastModified(Instant.now())
                .build();
    }

    public static FileMetadata createSimpleFileMetadata(String key) {
        return FileMetadata.builder()
                .key(key)
                .fileName(key)
                .contentType("text/plain")
                .size(100L)
                .lastModified(Instant.now())
                .build();
    }

    public static PresignedUrlRequest createPresignedDownloadRequest(String key, Integer expirationMinutes) {
        return PresignedUrlRequest.builder()
                .key(key)
                .expirationMinutes(expirationMinutes)
                .build();
    }

    public static PresignedUrlRequest createPresignedUploadRequest(String key, String contentType, Integer expirationMinutes) {
        return PresignedUrlRequest.builder()
                .key(key)
                .contentType(contentType)
                .expirationMinutes(expirationMinutes)
                .build();
    }

    public static PresignedUrlResponse createPresignedUrlResponse(String key, String url, Integer expirationMinutes) {
        return PresignedUrlResponse.builder()
                .url(url)
                .key(key)
                .expiresInMinutes(expirationMinutes)
                .build();
    }

    public static byte[] createTestContent(int sizeInBytes) {
        byte[] content = new byte[sizeInBytes];
        for (int i = 0; i < sizeInBytes; i++) {
            content[i] = (byte) ('A' + (i % 26));
        }
        return content;
    }

    public static byte[] createRandomContent(int sizeInBytes) {
        byte[] content = new byte[sizeInBytes];
        new java.util.Random().nextBytes(content);
        return content;
    }

    public static String createS3Url(String bucket, String key) {
        return String.format("https://%s.s3.amazonaws.com/%s", bucket, key);
    }

    public static String createPresignedS3Url(String bucket, String key, String signature) {
        return String.format("https://%s.s3.amazonaws.com/%s?X-Amz-Signature=%s", bucket, key, signature);
    }
}
