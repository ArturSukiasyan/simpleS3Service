package org.example.s3service.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PresignedUrlRequest {

    @NotBlank(message = "Key is required")
    private String key;

    private String contentType;

    @Min(value = 1, message = "Expiration must be at least 1 minute")
    private Integer expirationMinutes;
}
