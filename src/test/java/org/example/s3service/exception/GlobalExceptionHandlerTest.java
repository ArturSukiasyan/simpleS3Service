package org.example.s3service.exception;

import org.example.s3service.controller.S3Controller;
import org.example.s3service.dto.PresignedUrlRequest;
import org.example.s3service.service.S3Service;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(S3Controller.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private S3Service s3Service;

    private static final String BASE_URL = "/api/s3";

    @Test
    void handleS3OperationException_ShouldReturn500() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "content".getBytes()
        );

        when(s3Service.uploadFile(any(), any()))
                .thenThrow(new S3OperationException("S3 operation failed"));

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload").file(file))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("S3 operation failed"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void handleValidationException_ShouldReturn400() throws Exception {
        // Given - Invalid request with empty key
        String invalidRequest = "{\"key\":\"\",\"expirationMinutes\":30}";

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.key").value(containsString("required")));
    }

    @Test
    void handleValidationException_InvalidExpirationMinutes_ShouldReturn400() throws Exception {
        // Given - Invalid expiration (0 minutes)
        String invalidRequest = "{\"key\":\"test.txt\",\"expirationMinutes\":0}";

        // When & Then
        mockMvc.perform(post(BASE_URL + "/presigned/download")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data.expirationMinutes").exists());
    }

    @Test
    void handleIllegalArgumentException_ShouldReturn400() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "content".getBytes()
        );

        when(s3Service.uploadFile(any(), any()))
                .thenThrow(new IllegalArgumentException("Invalid argument provided"));

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid argument provided"));
    }

    @Test
    void handleGenericException_ShouldReturn500() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "content".getBytes()
        );

        when(s3Service.uploadFile(any(), any()))
                .thenThrow(new RuntimeException("Unexpected error"));

        // When & Then
        mockMvc.perform(multipart(BASE_URL + "/upload").file(file))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("An unexpected error occurred")))
                .andExpect(jsonPath("$.message").value(containsString("Unexpected error")));
    }
}
