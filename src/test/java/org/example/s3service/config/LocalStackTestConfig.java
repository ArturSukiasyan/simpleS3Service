package org.example.s3service.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import static org.testcontainers.containers.localstack.LocalStackContainer.Service.S3;

@TestConfiguration
public class LocalStackTestConfig {

    private static final String BUCKET_NAME = "test-bucket";
    private static final DockerImageName LOCALSTACK_IMAGE =
            DockerImageName.parse("localstack/localstack:3.0.0");

    private static LocalStackContainer localStackContainer;

    static {
        try {
            localStackContainer = new LocalStackContainer(LOCALSTACK_IMAGE)
                    .withServices(S3)
                    .withEnv("DEBUG", "1");
            localStackContainer.start();

            // Wait a bit for LocalStack to be fully ready
            Thread.sleep(2000);

            // Create test bucket
            try (S3Client s3Client = createS3Client(localStackContainer)) {
                s3Client.createBucket(CreateBucketRequest.builder()
                        .bucket(BUCKET_NAME)
                        .build());
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to start LocalStack", e);
        }
    }

    private static S3Client createS3Client(LocalStackContainer localStack) {
        return S3Client.builder()
                .endpointOverride(localStack.getEndpointOverride(S3))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(
                                        localStack.getAccessKey(),
                                        localStack.getSecretKey()
                                )
                        )
                )
                .region(Region.of(localStack.getRegion()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    @Bean
    @Primary
    public AwsS3Properties testAwsS3Properties() {
        AwsS3Properties properties = new AwsS3Properties();
        properties.setBucketName(BUCKET_NAME);
        properties.setRegion(localStackContainer.getRegion());
        properties.setAccessKey(localStackContainer.getAccessKey());
        properties.setSecretKey(localStackContainer.getSecretKey());
        properties.setEndpoint(localStackContainer.getEndpointOverride(S3).toString());
        properties.setPresignedUrlExpiration(60);
        return properties;
    }

    @Bean
    @Primary
    public S3Client testS3Client() {
        return createS3Client(localStackContainer);
    }

    @Bean
    @Primary
    public S3Presigner testS3Presigner() {
        return S3Presigner.builder()
                .endpointOverride(localStackContainer.getEndpointOverride(S3))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(
                                        localStackContainer.getAccessKey(),
                                        localStackContainer.getSecretKey()
                                )
                        )
                )
                .region(Region.of(localStackContainer.getRegion()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    public static LocalStackContainer getContainer() {
        return localStackContainer;
    }
}
