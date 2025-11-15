package org.example.s3service.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "aws.s3")
public class AwsS3Properties {

    private String bucketName;
    private String region;
    private String accessKey;
    private String secretKey;
    private String endpoint;
    private Integer presignedUrlExpiration = 60; // default 60 minutes
}
