package org.example.s3service.service;

import org.example.s3service.config.AwsS3Properties;
import org.example.s3service.dto.FileMetadata;
import org.example.s3service.dto.PresignedUrlResponse;
import org.example.s3service.exception.S3OperationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ServiceTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    @Mock
    private AwsS3Properties s3Properties;

    private S3Service s3Service;

    private static final String BUCKET_NAME = "test-bucket";
    private static final String TEST_KEY = "test-file.txt";
    private static final String CONTENT_TYPE = "text/plain";

    @BeforeEach
    void setUp() {
        lenient().when(s3Properties.getBucketName()).thenReturn(BUCKET_NAME);
        lenient().when(s3Properties.getPresignedUrlExpiration()).thenReturn(60);
        s3Service = new S3Service(s3Client, s3Presigner, s3Properties);
    }

    @Test
    void uploadFile_ShouldUploadSuccessfully() {
        // Given
        byte[] content = "test content".getBytes();
        MultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                CONTENT_TYPE,
                content
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        // When
        FileMetadata result = s3Service.uploadFile(file);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getKey()).isEqualTo("test.txt");
        assertThat(result.getFileName()).isEqualTo("test.txt");
        assertThat(result.getContentType()).isEqualTo(CONTENT_TYPE);
        assertThat(result.getSize()).isEqualTo(content.length);

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));

        PutObjectRequest capturedRequest = requestCaptor.getValue();
        assertThat(capturedRequest.bucket()).isEqualTo(BUCKET_NAME);
        assertThat(capturedRequest.key()).isEqualTo("test.txt");
        assertThat(capturedRequest.contentType()).isEqualTo(CONTENT_TYPE);
    }

    @Test
    void uploadFile_WithCustomKey_ShouldUseCustomKey() {
        // Given
        byte[] content = "test content".getBytes();
        MultipartFile file = new MockMultipartFile(
                "file",
                "original.txt",
                CONTENT_TYPE,
                content
        );
        String customKey = "custom-key.txt";

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        // When
        FileMetadata result = s3Service.uploadFile(file, customKey);

        // Then
        assertThat(result.getKey()).isEqualTo(customKey);
        assertThat(result.getFileName()).isEqualTo("original.txt");
    }

    @Test
    void uploadFile_WhenS3Fails_ShouldThrowException() {
        // Given
        MultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                CONTENT_TYPE,
                "content".getBytes()
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder()
                        .message("S3 error")
                        .awsErrorDetails(AwsErrorDetails.builder()
                                .errorMessage("Upload failed")
                                .build())
                        .build());

        // When & Then
        assertThatThrownBy(() -> s3Service.uploadFile(file))
                .isInstanceOf(S3OperationException.class)
                .hasMessageContaining("Failed to upload file to S3");
    }

    @Test
    void downloadFile_ShouldReturnFileStream() {
        // Given
        byte[] content = "test content".getBytes();
        GetObjectResponse response = GetObjectResponse.builder()
                .contentType(CONTENT_TYPE)
                .contentLength((long) content.length)
                .build();

        ResponseInputStream<GetObjectResponse> responseInputStream = new ResponseInputStream<>(
                response,
                AbortableInputStream.create(new ByteArrayInputStream(content))
        );

        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenReturn(responseInputStream);

        // When
        ResponseInputStream<GetObjectResponse> result = s3Service.downloadFile(TEST_KEY);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.response().contentType()).isEqualTo(CONTENT_TYPE);

        verify(s3Client).getObject(any(GetObjectRequest.class));
    }

    @Test
    void downloadFile_WhenFileNotFound_ShouldThrowException() {
        // Given
        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder()
                        .message("Key not found")
                        .build());

        // When & Then
        assertThatThrownBy(() -> s3Service.downloadFile(TEST_KEY))
                .isInstanceOf(S3OperationException.class)
                .hasMessageContaining("File not found");
    }

    @Test
    void deleteFile_ShouldDeleteSuccessfully() {
        // Given
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenReturn(DeleteObjectResponse.builder().build());

        // When
        s3Service.deleteFile(TEST_KEY);

        // Then
        ArgumentCaptor<DeleteObjectRequest> requestCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(requestCaptor.capture());

        DeleteObjectRequest capturedRequest = requestCaptor.getValue();
        assertThat(capturedRequest.bucket()).isEqualTo(BUCKET_NAME);
        assertThat(capturedRequest.key()).isEqualTo(TEST_KEY);
    }

    @Test
    void deleteFile_WhenS3Fails_ShouldThrowException() {
        // Given
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenThrow(S3Exception.builder()
                        .message("S3 error")
                        .awsErrorDetails(AwsErrorDetails.builder()
                                .errorMessage("Delete failed")
                                .build())
                        .build());

        // When & Then
        assertThatThrownBy(() -> s3Service.deleteFile(TEST_KEY))
                .isInstanceOf(S3OperationException.class)
                .hasMessageContaining("Failed to delete file from S3");
    }

    @Test
    void generatePresignedDownloadUrl_ShouldReturnUrl() throws Exception {
        // Given
        URL expectedUrl = new URL("https://test-bucket.s3.amazonaws.com/test-file.txt");
        PresignedGetObjectRequest presignedRequest = mock(PresignedGetObjectRequest.class);
        when(presignedRequest.url()).thenReturn(expectedUrl);

        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class)))
                .thenReturn(presignedRequest);

        // When
        PresignedUrlResponse result = s3Service.generatePresignedDownloadUrl(TEST_KEY);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUrl()).isEqualTo(expectedUrl.toString());
        assertThat(result.getKey()).isEqualTo(TEST_KEY);
        assertThat(result.getExpiresInMinutes()).isEqualTo(60);

        verify(s3Presigner).presignGetObject(any(GetObjectPresignRequest.class));
    }

    @Test
    void generatePresignedDownloadUrl_WithCustomExpiration_ShouldUseCustomExpiration() throws Exception {
        // Given
        int customExpiration = 120;
        URL expectedUrl = new URL("https://test-bucket.s3.amazonaws.com/test-file.txt");
        PresignedGetObjectRequest presignedRequest = mock(PresignedGetObjectRequest.class);
        when(presignedRequest.url()).thenReturn(expectedUrl);

        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class)))
                .thenReturn(presignedRequest);

        // When
        PresignedUrlResponse result = s3Service.generatePresignedDownloadUrl(TEST_KEY, customExpiration);

        // Then
        assertThat(result.getExpiresInMinutes()).isEqualTo(customExpiration);
    }

    @Test
    void generatePresignedUploadUrl_ShouldReturnUrl() throws Exception {
        // Given
        URL expectedUrl = new URL("https://test-bucket.s3.amazonaws.com/test-file.txt");
        PresignedPutObjectRequest presignedRequest = mock(PresignedPutObjectRequest.class);
        when(presignedRequest.url()).thenReturn(expectedUrl);

        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class)))
                .thenReturn(presignedRequest);

        // When
        PresignedUrlResponse result = s3Service.generatePresignedUploadUrl(TEST_KEY, CONTENT_TYPE);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUrl()).isEqualTo(expectedUrl.toString());
        assertThat(result.getKey()).isEqualTo(TEST_KEY);
        assertThat(result.getExpiresInMinutes()).isEqualTo(60);

        verify(s3Presigner).presignPutObject(any(PutObjectPresignRequest.class));
    }

    @Test
    void listFiles_ShouldReturnFileList() {
        // Given
        S3Object obj1 = S3Object.builder()
                .key("file1.txt")
                .size(100L)
                .lastModified(Instant.now())
                .build();

        S3Object obj2 = S3Object.builder()
                .key("file2.txt")
                .size(200L)
                .lastModified(Instant.now())
                .build();

        ListObjectsV2Response response = ListObjectsV2Response.builder()
                .contents(Arrays.asList(obj1, obj2))
                .build();

        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(response);

        // When
        List<FileMetadata> result = s3Service.listFiles();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getKey()).isEqualTo("file1.txt");
        assertThat(result.get(0).getSize()).isEqualTo(100L);
        assertThat(result.get(1).getKey()).isEqualTo("file2.txt");
        assertThat(result.get(1).getSize()).isEqualTo(200L);
    }

    @Test
    void listFiles_WhenEmpty_ShouldReturnEmptyList() {
        // Given
        ListObjectsV2Response response = ListObjectsV2Response.builder()
                .contents(Arrays.asList())
                .build();

        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(response);

        // When
        List<FileMetadata> result = s3Service.listFiles();

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void fileExists_WhenFileExists_ShouldReturnTrue() {
        // Given
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().build());

        // When
        boolean result = s3Service.fileExists(TEST_KEY);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    void fileExists_WhenFileNotFound_ShouldReturnFalse() {
        // Given
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().build());

        // When
        boolean result = s3Service.fileExists(TEST_KEY);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void fileExists_WhenS3Fails_ShouldThrowException() {
        // Given
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder()
                        .message("S3 error")
                        .awsErrorDetails(AwsErrorDetails.builder()
                                .errorMessage("Check failed")
                                .build())
                        .build());

        // When & Then
        assertThatThrownBy(() -> s3Service.fileExists(TEST_KEY))
                .isInstanceOf(S3OperationException.class)
                .hasMessageContaining("Failed to check file existence");
    }
}
