package org.example.s3service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.s3service.dto.FileMetadata;
import org.example.s3service.dto.PresignedUrlRequest;
import org.example.s3service.dto.PresignedUrlResponse;
import org.example.s3service.exception.S3OperationException;
import org.example.s3service.service.S3Service;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(S3Controller.class)
class S3ControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private S3Service s3Service;

    private static final String BASE_URL = "/api/s3";

    @Test
    void uploadFile_ShouldReturnSuccess() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "test content".getBytes()
        );

        FileMetadata metadata = FileMetadata.builder()
                .key("test.txt")
                .fileName("test.txt")
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .size(12L)
                .build();

        when(s3Service.uploadFile(any(), isNull())).thenReturn(metadata);

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("File uploaded successfully"))
                .andExpect(jsonPath("$.data.key").value("test.txt"))
                .andExpect(jsonPath("$.data.fileName").value("test.txt"))
                .andExpect(jsonPath("$.data.contentType").value(MediaType.TEXT_PLAIN_VALUE))
                .andExpect(jsonPath("$.data.size").value(12));
    }

    @Test
    void uploadFile_WithCustomKey_ShouldReturnSuccess() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "original.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "test content".getBytes()
        );

        String customKey = "custom-key.txt";

        FileMetadata metadata = FileMetadata.builder()
                .key(customKey)
                .fileName("original.txt")
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .size(12L)
                .build();

        when(s3Service.uploadFile(any(), eq(customKey))).thenReturn(metadata);

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload")
                        .file(file)
                        .param("key", customKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.key").value(customKey))
                .andExpect(jsonPath("$.data.fileName").value("original.txt"));
    }

    @Test
    void uploadFile_WhenServiceFails_ShouldReturnError() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "test content".getBytes()
        );

        when(s3Service.uploadFile(any(), isNull()))
                .thenThrow(new S3OperationException("Upload failed"));

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload")
                        .file(file))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Upload failed"));
    }

    @Test
    void downloadFile_ShouldReturnFile() throws Exception {
        // Given
        String key = "test.txt";
        byte[] content = "test content".getBytes();

        GetObjectResponse response = GetObjectResponse.builder()
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .contentLength((long) content.length)
                .build();

        ResponseInputStream<GetObjectResponse> responseInputStream = new ResponseInputStream<>(
                response,
                AbortableInputStream.create(new ByteArrayInputStream(content))
        );

        when(s3Service.downloadFile(key)).thenReturn(responseInputStream);

        // When & Then
        mockMvc.perform(get(BASE_URL + "/download/{key}", key))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.TEXT_PLAIN_VALUE))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"" + key + "\""))
                .andExpect(content().bytes(content));
    }

    @Test
    void downloadFile_WhenFileNotFound_ShouldReturnError() throws Exception {
        // Given
        String key = "nonexistent.txt";
        when(s3Service.downloadFile(key))
                .thenThrow(new S3OperationException("File not found: " + key));

        // When & Then
        mockMvc.perform(get(BASE_URL + "/download/{key}", key))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("File not found")));
    }

    @Test
    void deleteFile_ShouldReturnSuccess() throws Exception {
        // Given
        String key = "test.txt";

        // When & Then
        mockMvc.perform(delete(BASE_URL + "/delete/{key}", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("File deleted successfully"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void deleteFile_WhenServiceFails_ShouldReturnError() throws Exception {
        // Given
        String key = "test.txt";
        doThrow(new S3OperationException("Delete failed"))
                .when(s3Service).deleteFile(key);

        // When & Then
        mockMvc.perform(delete(BASE_URL + "/delete/{key}", key))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Delete failed"));
    }

    @Test
    void listFiles_ShouldReturnFileList() throws Exception {
        // Given
        List<FileMetadata> files = Arrays.asList(
                FileMetadata.builder()
                        .key("file1.txt")
                        .size(100L)
                        .lastModified(Instant.now())
                        .build(),
                FileMetadata.builder()
                        .key("file2.txt")
                        .size(200L)
                        .lastModified(Instant.now())
                        .build()
        );

        when(s3Service.listFiles()).thenReturn(files);

        // When & Then
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].key").value("file1.txt"))
                .andExpect(jsonPath("$.data[0].size").value(100))
                .andExpect(jsonPath("$.data[1].key").value("file2.txt"))
                .andExpect(jsonPath("$.data[1].size").value(200));
    }

    @Test
    void listFiles_WhenEmpty_ShouldReturnEmptyList() throws Exception {
        // Given
        when(s3Service.listFiles()).thenReturn(Arrays.asList());

        // When & Then
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void fileExists_WhenFileExists_ShouldReturnTrue() throws Exception {
        // Given
        String key = "test.txt";
        when(s3Service.fileExists(key)).thenReturn(true);

        // When & Then
        mockMvc.perform(get(BASE_URL + "/exists/{key}", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(true));
    }

    @Test
    void fileExists_WhenFileNotFound_ShouldReturnFalse() throws Exception {
        // Given
        String key = "nonexistent.txt";
        when(s3Service.fileExists(key)).thenReturn(false);

        // When & Then
        mockMvc.perform(get(BASE_URL + "/exists/{key}", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(false));
    }

    @Test
    void generatePresignedDownloadUrl_ShouldReturnUrl() throws Exception {
        // Given
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key("test.txt")
                .expirationMinutes(30)
                .build();

        PresignedUrlResponse response = PresignedUrlResponse.builder()
                .url("https://test-bucket.s3.amazonaws.com/test.txt?signature=xyz")
                .key("test.txt")
                .expiresInMinutes(30)
                .build();

        when(s3Service.generatePresignedDownloadUrl(eq("test.txt"), eq(30)))
                .thenReturn(response);

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Presigned download URL generated"))
                .andExpect(jsonPath("$.data.url").value(containsString("test-bucket.s3.amazonaws.com")))
                .andExpect(jsonPath("$.data.key").value("test.txt"))
                .andExpect(jsonPath("$.data.expiresInMinutes").value(30));
    }

    @Test
    void generatePresignedDownloadUrl_WithoutExpiration_ShouldUseDefault() throws Exception {
        // Given
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key("test.txt")
                .build();

        PresignedUrlResponse response = PresignedUrlResponse.builder()
                .url("https://test-bucket.s3.amazonaws.com/test.txt")
                .key("test.txt")
                .expiresInMinutes(60)
                .build();

        when(s3Service.generatePresignedDownloadUrl("test.txt"))
                .thenReturn(response);

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.expiresInMinutes").value(60));
    }

    @Test
    void generatePresignedDownloadUrl_WithInvalidRequest_ShouldReturnBadRequest() throws Exception {
        // Given - empty key
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key("")
                .build();

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void generatePresignedUploadUrl_ShouldReturnUrl() throws Exception {
        // Given
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key("new-file.txt")
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .expirationMinutes(60)
                .build();

        PresignedUrlResponse response = PresignedUrlResponse.builder()
                .url("https://test-bucket.s3.amazonaws.com/new-file.txt?signature=xyz")
                .key("new-file.txt")
                .expiresInMinutes(60)
                .build();

        when(s3Service.generatePresignedUploadUrl(
                eq("new-file.txt"),
                eq(MediaType.TEXT_PLAIN_VALUE),
                eq(60)))
                .thenReturn(response);

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Presigned upload URL generated"))
                .andExpect(jsonPath("$.data.url").value(containsString("test-bucket.s3.amazonaws.com")))
                .andExpect(jsonPath("$.data.key").value("new-file.txt"))
                .andExpect(jsonPath("$.data.expiresInMinutes").value(60));
    }

    @Test
    void generatePresignedUploadUrl_WithoutContentType_ShouldUseDefault() throws Exception {
        // Given
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key("file.bin")
                .build();

        PresignedUrlResponse response = PresignedUrlResponse.builder()
                .url("https://test-bucket.s3.amazonaws.com/file.bin")
                .key("file.bin")
                .expiresInMinutes(60)
                .build();

        when(s3Service.generatePresignedUploadUrl(
                eq("file.bin"),
                eq("application/octet-stream")))
                .thenReturn(response);

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
