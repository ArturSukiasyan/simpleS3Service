# Simple S3 Service

A Spring Boot REST API for S3 file operations with LocalStack support for local development.

## Features

- Upload files to S3
- Download files from S3
- Delete files from S3
- Generate presigned URLs for upload and download
- List all files in bucket
- Check file existence
- LocalStack support for local testing
- Fully Dockerized
- Exception handling and validation
- Structured API responses
- Comprehensive unit and integration tests

## Technologies

- Java 17
- Spring Boot 3.2.0
- AWS SDK for Java 2.x
- Maven
- Docker & Docker Compose
- LocalStack (for local S3 emulation)
- Lombok
- JUnit 5 & Mockito (for testing)
- TestContainers (for integration testing)

## Prerequisites

- Java 17 or higher
- Maven 3.6+
- Docker and Docker Compose (for containerized deployment)

## Project Structure

```
simpleS3Service/
├── src/
│   └── main/
│       ├── java/org/example/s3service/
│       │   ├── config/           # AWS S3 configuration
│       │   ├── controller/       # REST API controllers
│       │   ├── dto/              # Data Transfer Objects
│       │   ├── exception/        # Custom exceptions and handlers
│       │   ├── service/          # Business logic
│       │   └── S3ServiceApplication.java
│       └── resources/
│           ├── application.yml
│           └── application-localstack.yml
├── Dockerfile
├── docker-compose.yml
├── init-localstack.sh
└── pom.xml
```

## Configuration

### Application Properties

#### Default Configuration (`application.yml`)
```yaml
aws:
  s3:
    bucket-name: ${AWS_S3_BUCKET:my-bucket}
    region: ${AWS_REGION:us-east-1}
    access-key: ${AWS_ACCESS_KEY_ID:}
    secret-key: ${AWS_SECRET_ACCESS_KEY:}
    endpoint: ${AWS_ENDPOINT:}
    presigned-url-expiration: ${PRESIGNED_URL_EXPIRATION:60}
```

#### LocalStack Configuration (`application-localstack.yml`)
```yaml
aws:
  s3:
    bucket-name: test-bucket
    region: us-east-1
    access-key: test
    secret-key: test
    endpoint: http://localhost:4566
```

### Environment Variables

- `AWS_S3_BUCKET`: S3 bucket name
- `AWS_REGION`: AWS region (default: us-east-1)
- `AWS_ACCESS_KEY_ID`: AWS access key
- `AWS_SECRET_ACCESS_KEY`: AWS secret key
- `AWS_ENDPOINT`: Custom S3 endpoint (for LocalStack or S3-compatible services)
- `PRESIGNED_URL_EXPIRATION`: Presigned URL expiration in minutes (default: 60)

## Running the Application

### Option 1: Local Development with LocalStack

1. **Start LocalStack**:
```bash
docker-compose up localstack -d
```

2. **Run the application**:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=localstack
```

Or with Maven:
```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=localstack"
```

### Option 2: Docker Compose (Recommended)

Run both LocalStack and the application:
```bash
docker-compose up --build
```

This will:
- Start LocalStack on port 4566
- Create the `test-bucket` automatically
- Build and start the Spring Boot application on port 8080

### Option 3: Using Real AWS S3

1. **Set environment variables**:
```bash
export AWS_S3_BUCKET=your-bucket-name
export AWS_REGION=us-east-1
export AWS_ACCESS_KEY_ID=your-access-key
export AWS_SECRET_ACCESS_KEY=your-secret-key
```

2. **Run the application**:
```bash
./mvnw spring-boot:run
```

## API Endpoints

Base URL: `http://localhost:8080/api/s3`

### 1. Upload File
```http
POST /api/s3/upload
Content-Type: multipart/form-data

Parameters:
- file: (file) The file to upload
- key: (optional) Custom key/filename in S3

Response:
{
  "success": true,
  "message": "File uploaded successfully",
  "data": {
    "key": "example.txt",
    "fileName": "example.txt",
    "contentType": "text/plain",
    "size": 1024
  },
  "timestamp": "2025-11-15T10:30:00"
}
```

**cURL Example**:
```bash
curl -X POST http://localhost:8080/api/s3/upload \
  -F "file=@/path/to/file.txt" \
  -F "key=my-custom-key.txt"
```

### 2. Download File
```http
GET /api/s3/download/{key}

Response: Binary file data
```

**cURL Example**:
```bash
curl -X GET http://localhost:8080/api/s3/download/example.txt \
  --output downloaded-file.txt
```

### 3. Delete File
```http
DELETE /api/s3/delete/{key}

Response:
{
  "success": true,
  "message": "File deleted successfully",
  "data": null,
  "timestamp": "2025-11-15T10:35:00"
}
```

**cURL Example**:
```bash
curl -X DELETE http://localhost:8080/api/s3/delete/example.txt
```

### 4. List All Files
```http
GET /api/s3/files

Response:
{
  "success": true,
  "data": [
    {
      "key": "file1.txt",
      "size": 1024,
      "lastModified": "2025-11-15T10:00:00Z"
    },
    {
      "key": "file2.jpg",
      "size": 2048,
      "lastModified": "2025-11-15T10:15:00Z"
    }
  ],
  "timestamp": "2025-11-15T10:40:00"
}
```

**cURL Example**:
```bash
curl -X GET http://localhost:8080/api/s3/files
```

### 5. Check File Existence
```http
GET /api/s3/exists/{key}

Response:
{
  "success": true,
  "data": true,
  "timestamp": "2025-11-15T10:45:00"
}
```

**cURL Example**:
```bash
curl -X GET http://localhost:8080/api/s3/exists/example.txt
```

### 6. Generate Presigned Download URL
```http
POST /api/s3/presigned/download
Content-Type: application/json

Body:
{
  "key": "example.txt",
  "expirationMinutes": 30
}

Response:
{
  "success": true,
  "message": "Presigned download URL generated",
  "data": {
    "url": "https://s3.amazonaws.com/bucket/example.txt?X-Amz-...",
    "key": "example.txt",
    "expiresInMinutes": 30
  },
  "timestamp": "2025-11-15T10:50:00"
}
```

**cURL Example**:
```bash
curl -X POST http://localhost:8080/api/s3/presigned/download \
  -H "Content-Type: application/json" \
  -d '{
    "key": "example.txt",
    "expirationMinutes": 30
  }'
```

### 7. Generate Presigned Upload URL
```http
POST /api/s3/presigned/upload
Content-Type: application/json

Body:
{
  "key": "new-file.txt",
  "contentType": "text/plain",
  "expirationMinutes": 60
}

Response:
{
  "success": true,
  "message": "Presigned upload URL generated",
  "data": {
    "url": "https://s3.amazonaws.com/bucket/new-file.txt?X-Amz-...",
    "key": "new-file.txt",
    "expiresInMinutes": 60
  },
  "timestamp": "2025-11-15T10:55:00"
}
```

**cURL Example**:
```bash
curl -X POST http://localhost:8080/api/s3/presigned/upload \
  -H "Content-Type: application/json" \
  -d '{
    "key": "new-file.txt",
    "contentType": "text/plain",
    "expirationMinutes": 60
  }'
```

**Using the presigned upload URL**:
```bash
# Get the presigned URL first
PRESIGNED_URL=$(curl -s -X POST http://localhost:8080/api/s3/presigned/upload \
  -H "Content-Type: application/json" \
  -d '{"key": "test.txt", "contentType": "text/plain"}' \
  | jq -r '.data.url')

# Upload file using the presigned URL
curl -X PUT "$PRESIGNED_URL" \
  -H "Content-Type: text/plain" \
  --data-binary "@file.txt"
```

## Testing with LocalStack

### Using AWS CLI with LocalStack

1. **Configure AWS CLI for LocalStack**:
```bash
export AWS_ACCESS_KEY_ID=test
export AWS_SECRET_ACCESS_KEY=test
export AWS_DEFAULT_REGION=us-east-1
```

2. **List buckets**:
```bash
aws --endpoint-url=http://localhost:4566 s3 ls
```

3. **Upload file directly to LocalStack**:
```bash
aws --endpoint-url=http://localhost:4566 s3 cp file.txt s3://test-bucket/
```

4. **List files in bucket**:
```bash
aws --endpoint-url=http://localhost:4566 s3 ls s3://test-bucket/
```

## Building and Running

### Build JAR
```bash
./mvnw clean package
```

### Run JAR
```bash
java -jar target/simpleS3Service-1.0-SNAPSHOT.jar
```

### Build Docker Image
```bash
docker build -t simple-s3-service .
```

### Run Docker Container
```bash
docker run -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=localstack \
  -e AWS_ENDPOINT=http://localstack:4566 \
  simple-s3-service
```

## Testing

The project includes comprehensive unit and integration tests.

### Test Structure

```
src/test/java/org/example/s3service/
├── config/
│   └── LocalStackTestConfig.java      # TestContainers LocalStack configuration
├── controller/
│   └── S3ControllerTest.java         # Unit tests for REST controller
├── exception/
│   └── GlobalExceptionHandlerTest.java  # Exception handling tests
├── integration/
│   └── S3IntegrationTest.java        # Full integration tests with LocalStack
├── service/
│   └── S3ServiceTest.java            # Unit tests for S3 service
└── TestUtils.java                    # Test utilities and helpers
```

### Running Tests

**Important**: Integration tests require Docker to be running to start LocalStack containers.

#### Run all tests (requires Docker):
```bash
mvn test
```

#### Run only unit tests (no Docker required):
```bash
mvn test -Dtest="!*IntegrationTest"
```

Or specify test classes:
```bash
mvn test -Dtest="S3ServiceTest,S3ControllerTest,GlobalExceptionHandlerTest"
```

#### Run only integration tests (requires Docker):
```bash
mvn test -Dtest="*IntegrationTest"
```

#### Run tests with coverage:
```bash
mvn test jacoco:report
```

#### Skip tests during build:
```bash
mvn clean install -DskipTests
```

### Test Categories

#### Unit Tests
- **S3ServiceTest**: Tests S3 service business logic using mocked S3 client
  - File upload/download/delete operations
  - Presigned URL generation
  - Error handling
  - File existence checks

- **S3ControllerTest**: Tests REST API endpoints using MockMvc
  - Request/response handling
  - Validation
  - Error responses
  - Content type handling

- **GlobalExceptionHandlerTest**: Tests exception handling
  - S3 operation exceptions
  - Validation errors
  - Generic error handling

#### Integration Tests
- **S3IntegrationTest**: End-to-end tests using TestContainers with LocalStack
  - Full workflow testing (upload → list → download → delete)
  - Real S3 operations against LocalStack
  - Presigned URL generation and validation
  - Large file handling
  - Multi-file operations

### Test Configuration

Integration tests use **TestContainers** to spin up a LocalStack container automatically. The container is reused across tests for better performance.

Required for integration tests:
- Docker must be running
- TestContainers will automatically pull the LocalStack image

### Test Coverage

The test suite covers:
- ✅ All S3 operations (upload, download, delete, list, exists)
- ✅ Presigned URL generation for both upload and download
- ✅ Custom key handling
- ✅ Error scenarios and exception handling
- ✅ Validation of request parameters
- ✅ Large file uploads
- ✅ Full workflow integration tests

## Health Check

Check if the application is running:
```bash
curl http://localhost:8080/actuator/health
```

## Troubleshooting

### LocalStack connection issues
- Ensure LocalStack is running: `docker ps | grep localstack`
- Check LocalStack logs: `docker logs localstack-s3`
- Verify bucket exists: `aws --endpoint-url=http://localhost:4566 s3 ls`

### File upload fails
- Check file size limits in `application.yml` (default: 100MB)
- Verify bucket exists and credentials are correct
- Check application logs for detailed error messages

### Presigned URLs not working
- Ensure the endpoint URL is accessible from where you're using the presigned URL
- For LocalStack, presigned URLs will use `http://localhost:4566`
- Check URL expiration time

## License

This project is licensed under the MIT License.

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.
