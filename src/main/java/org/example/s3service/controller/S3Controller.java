package org.example.s3service.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.s3service.dto.ApiResponse;
import org.example.s3service.dto.FileMetadata;
import org.example.s3service.dto.PresignedUrlRequest;
import org.example.s3service.dto.PresignedUrlResponse;
import org.example.s3service.service.S3Service;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/s3")
@RequiredArgsConstructor
public class S3Controller {

    private final S3Service s3Service;

    /**
     * Upload a file to S3
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<FileMetadata>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "key", required = false) String key) {

        log.info("Received file upload request: {}", file.getOriginalFilename());

        FileMetadata metadata = s3Service.uploadFile(file, key);

        return ResponseEntity.ok(ApiResponse.success("File uploaded successfully", metadata));
    }

    /**
     * Download a file from S3
     */
    @GetMapping("/download/{key}")
    public ResponseEntity<InputStreamResource> downloadFile(@PathVariable String key) {

        log.info("Received file download request for key: {}", key);

        ResponseInputStream<GetObjectResponse> s3Object = s3Service.downloadFile(key);
        GetObjectResponse response = s3Object.response();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(response.contentType()))
                .contentLength(response.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + key + "\"")
                .body(new InputStreamResource(s3Object));
    }

    /**
     * Delete a file from S3
     */
    @DeleteMapping("/delete/{key}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@PathVariable String key) {

        log.info("Received file delete request for key: {}", key);

        s3Service.deleteFile(key);

        return ResponseEntity.ok(ApiResponse.success("File deleted successfully", null));
    }

    /**
     * List all files in the bucket
     */
    @GetMapping("/files")
    public ResponseEntity<ApiResponse<List<FileMetadata>>> listFiles() {

        log.info("Received request to list all files");

        List<FileMetadata> files = s3Service.listFiles();

        return ResponseEntity.ok(ApiResponse.success(files));
    }

    /**
     * Check if a file exists
     */
    @GetMapping("/exists/{key}")
    public ResponseEntity<ApiResponse<Boolean>> fileExists(@PathVariable String key) {

        log.info("Received request to check if file exists: {}", key);

        boolean exists = s3Service.fileExists(key);

        return ResponseEntity.ok(ApiResponse.success(exists));
    }

    /**
     * Generate presigned URL for downloading a file
     */
    @PostMapping("/presigned/download")
    public ResponseEntity<ApiResponse<PresignedUrlResponse>> generatePresignedDownloadUrl(
            @Valid @RequestBody PresignedUrlRequest request) {

        log.info("Received request to generate presigned download URL for key: {}", request.getKey());

        PresignedUrlResponse response;
        if (request.getExpirationMinutes() != null) {
            response = s3Service.generatePresignedDownloadUrl(request.getKey(), request.getExpirationMinutes());
        } else {
            response = s3Service.generatePresignedDownloadUrl(request.getKey());
        }

        return ResponseEntity.ok(ApiResponse.success("Presigned download URL generated", response));
    }

    /**
     * Generate presigned URL for uploading a file
     */
    @PostMapping("/presigned/upload")
    public ResponseEntity<ApiResponse<PresignedUrlResponse>> generatePresignedUploadUrl(
            @Valid @RequestBody PresignedUrlRequest request) {

        log.info("Received request to generate presigned upload URL for key: {}", request.getKey());

        String contentType = request.getContentType() != null ? request.getContentType() : "application/octet-stream";

        PresignedUrlResponse response;
        if (request.getExpirationMinutes() != null) {
            response = s3Service.generatePresignedUploadUrl(request.getKey(), contentType, request.getExpirationMinutes());
        } else {
            response = s3Service.generatePresignedUploadUrl(request.getKey(), contentType);
        }

        return ResponseEntity.ok(ApiResponse.success("Presigned upload URL generated", response));
    }
}
