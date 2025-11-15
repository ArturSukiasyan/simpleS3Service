package org.example.s3service.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.s3service.config.LocalStackTestConfig;
import org.example.s3service.dto.PresignedUrlRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.Arrays;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(LocalStackTestConfig.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S3IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private S3Client s3Client;

    private static final String BASE_URL = "/api/s3";
    private static final String TEST_BUCKET = "test-bucket";

    @BeforeEach
    void setUp() {
        // Clean up any existing test files
        cleanupBucket();
    }

    @AfterEach
    void tearDown() {
        // Clean up after each test
        cleanupBucket();
    }

    private void cleanupBucket() {
        try {
            var listResponse = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                    .bucket(TEST_BUCKET)
                    .build());

            listResponse.contents().forEach(s3Object -> {
                s3Client.deleteObject(DeleteObjectRequest.builder()
                        .bucket(TEST_BUCKET)
                        .key(s3Object.key())
                        .build());
            });
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }

    @Test
    @Order(1)
    void uploadFile_Integration_ShouldUploadSuccessfully() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "integration-test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Integration test content".getBytes()
        );

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("File uploaded successfully"))
                .andExpect(jsonPath("$.data.key").value("integration-test.txt"))
                .andExpect(jsonPath("$.data.fileName").value("integration-test.txt"))
                .andExpect(jsonPath("$.data.contentType").value(MediaType.TEXT_PLAIN_VALUE))
                .andExpect(jsonPath("$.data.size").value(24));

        // Verify file exists in S3
        var listResponse = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                .bucket(TEST_BUCKET)
                .build());

        Assertions.assertEquals(1, listResponse.contents().size());
        Assertions.assertEquals("integration-test.txt", listResponse.contents().get(0).key());
    }

    @Test
    @Order(2)
    void uploadFile_WithCustomKey_Integration() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "original.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Test content".getBytes()
        );
        String customKey = "custom/path/file.txt";

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload")
                        .file(file)
                        .param("key", customKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.key").value(customKey))
                .andExpect(jsonPath("$.data.fileName").value("original.txt"));
    }

    @Test
    @Order(3)
    void downloadFile_Integration_ShouldDownloadSuccessfully() throws Exception {
        // Given - Upload a file first
        String key = "download-test.txt";
        byte[] content = "Download test content".getBytes();

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(TEST_BUCKET)
                        .key(key)
                        .contentType(MediaType.TEXT_PLAIN_VALUE)
                        .build(),
                RequestBody.fromBytes(content)
        );

        // When & Then
        mockMvc.perform(get(BASE_URL + "/download/{key}", key))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.TEXT_PLAIN_VALUE))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"" + key + "\""))
                .andExpect(content().bytes(content));
    }

    @Test
    @Order(4)
    void downloadFile_WhenNotExists_ShouldReturnError() throws Exception {
        // When & Then
        mockMvc.perform(get(BASE_URL + "/download/{key}", "nonexistent.txt"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("File not found")));
    }

    @Test
    @Order(5)
    void deleteFile_Integration_ShouldDeleteSuccessfully() throws Exception {
        // Given - Upload a file first
        String key = "delete-test.txt";
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(TEST_BUCKET)
                        .key(key)
                        .build(),
                RequestBody.fromBytes("Delete me".getBytes())
        );

        // Verify file exists
        var listBefore = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                .bucket(TEST_BUCKET)
                .build());
        Assertions.assertEquals(1, listBefore.contents().size());

        // When
        mockMvc.perform(delete(BASE_URL + "/delete/{key}", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("File deleted successfully"));

        // Then - Verify file is deleted
        var listAfter = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                .bucket(TEST_BUCKET)
                .build());
        Assertions.assertEquals(0, listAfter.contents().size());
    }

    @Test
    @Order(6)
    void listFiles_Integration_ShouldReturnAllFiles() throws Exception {
        // Given - Upload multiple files
        s3Client.putObject(
                PutObjectRequest.builder().bucket(TEST_BUCKET).key("file1.txt").build(),
                RequestBody.fromBytes("Content 1".getBytes())
        );
        s3Client.putObject(
                PutObjectRequest.builder().bucket(TEST_BUCKET).key("file2.txt").build(),
                RequestBody.fromBytes("Content 2".getBytes())
        );
        s3Client.putObject(
                PutObjectRequest.builder().bucket(TEST_BUCKET).key("file3.txt").build(),
                RequestBody.fromBytes("Content 3".getBytes())
        );

        // When & Then
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[*].key", containsInAnyOrder("file1.txt", "file2.txt", "file3.txt")));
    }

    @Test
    @Order(7)
    void listFiles_WhenEmpty_ShouldReturnEmptyArray() throws Exception {
        // When & Then
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @Order(8)
    void fileExists_Integration_ShouldReturnCorrectStatus() throws Exception {
        // Given
        String existingKey = "exists.txt";
        String nonExistingKey = "not-exists.txt";

        s3Client.putObject(
                PutObjectRequest.builder().bucket(TEST_BUCKET).key(existingKey).build(),
                RequestBody.fromBytes("Content".getBytes())
        );

        // When & Then - File exists
        mockMvc.perform(get(BASE_URL + "/exists/{key}", existingKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(true));

        // When & Then - File does not exist
        mockMvc.perform(get(BASE_URL + "/exists/{key}", nonExistingKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(false));
    }

    @Test
    @Order(9)
    void generatePresignedDownloadUrl_Integration_ShouldReturnValidUrl() throws Exception {
        // Given - Upload a file first
        String key = "presigned-download.txt";
        s3Client.putObject(
                PutObjectRequest.builder().bucket(TEST_BUCKET).key(key).build(),
                RequestBody.fromBytes("Presigned content".getBytes())
        );

        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key(key)
                .expirationMinutes(30)
                .build();

        // When & Then
        MvcResult result = mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Presigned download URL generated"))
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andExpect(jsonPath("$.data.key").value(key))
                .andExpect(jsonPath("$.data.expiresInMinutes").value(30))
                .andReturn();

        // Verify URL format contains expected elements
        String responseBody = result.getResponse().getContentAsString();
        Assertions.assertTrue(responseBody.contains("http"));
        Assertions.assertTrue(responseBody.contains(key));
    }

    @Test
    @Order(10)
    void generatePresignedUploadUrl_Integration_ShouldReturnValidUrl() throws Exception {
        // Given
        String key = "presigned-upload.txt";
        PresignedUrlRequest request = PresignedUrlRequest.builder()
                .key(key)
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .expirationMinutes(60)
                .build();

        // When & Then
        MvcResult result = mockMvc.perform(post(BASE_URL + "/presigned/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Presigned upload URL generated"))
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andExpect(jsonPath("$.data.key").value(key))
                .andExpect(jsonPath("$.data.expiresInMinutes").value(60))
                .andReturn();

        // Verify URL format
        String responseBody = result.getResponse().getContentAsString();
        Assertions.assertTrue(responseBody.contains("http"));
        Assertions.assertTrue(responseBody.contains(key));
    }

    @Test
    @Order(11)
    void fullWorkflow_Integration_UploadListDownloadDelete() throws Exception {
        // 1. Upload a file
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "workflow-test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Workflow test content".getBytes()
        );

        mockMvc.perform(multipart(BASE_URL + "/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 2. List files - should contain our file
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].key").value("workflow-test.txt"));

        // 3. Check file exists
        mockMvc.perform(get(BASE_URL + "/exists/workflow-test.txt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));

        // 4. Download the file
        mockMvc.perform(get(BASE_URL + "/download/workflow-test.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string("Workflow test content"));

        // 5. Delete the file
        mockMvc.perform(delete(BASE_URL + "/delete/workflow-test.txt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 6. Verify file is deleted
        mockMvc.perform(get(BASE_URL + "/exists/workflow-test.txt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(false));

        // 7. List files - should be empty
        mockMvc.perform(get(BASE_URL + "/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @Order(12)
    void uploadLargeFile_Integration_ShouldSucceed() throws Exception {
        // Given - Create a larger file (1MB)
        byte[] largeContent = new byte[1024 * 1024]; // 1MB
        Arrays.fill(largeContent, (byte) 'A');

        MockMultipartFile largeFile = new MockMultipartFile(
                "file",
                "large-file.bin",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                largeContent
        );

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload").file(largeFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.key").value("large-file.bin"))
                .andExpect(jsonPath("$.data.size").value(1024 * 1024));

        // Verify file was uploaded
        mockMvc.perform(get(BASE_URL + "/exists/large-file.bin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
    }
}
