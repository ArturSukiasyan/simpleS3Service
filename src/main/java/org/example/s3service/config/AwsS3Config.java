package org.example.s3service.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class AwsS3Config {

    private final AwsS3Properties s3Properties;

    @Bean
    public S3Client s3Client() {
        var builder = S3Client.builder()
                .region(Region.of(s3Properties.getRegion()))
                .credentialsProvider(getCredentialsProvider());

        // Configure for LocalStack or custom endpoint if specified
        if (s3Properties.getEndpoint() != null && !s3Properties.getEndpoint().isEmpty()) {
            log.info("Using custom S3 endpoint: {}", s3Properties.getEndpoint());
            builder.endpointOverride(URI.create(s3Properties.getEndpoint()))
                    .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true) // Required for LocalStack
                            .build());
        }

        return builder.build();
    }

    @Bean
    public S3Presigner s3Presigner() {
        var builder = S3Presigner.builder()
                .region(Region.of(s3Properties.getRegion()))
                .credentialsProvider(getCredentialsProvider());

        // Configure for LocalStack or custom endpoint if specified
        if (s3Properties.getEndpoint() != null && !s3Properties.getEndpoint().isEmpty()) {
            builder.endpointOverride(URI.create(s3Properties.getEndpoint()))
                    .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true)
                            .build());
        }

        return builder.build();
    }

    private AwsCredentialsProvider getCredentialsProvider() {
        // Use explicit credentials if provided, otherwise use default credential chain
        if (s3Properties.getAccessKey() != null && !s3Properties.getAccessKey().isEmpty() &&
                s3Properties.getSecretKey() != null && !s3Properties.getSecretKey().isEmpty()) {
            log.info("Using static credentials from configuration");
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(
                            s3Properties.getAccessKey(),
                            s3Properties.getSecretKey()
                    )
            );
        } else {
            log.info("Using default AWS credentials provider chain");
            return DefaultCredentialsProvider.create();
        }
    }
}
