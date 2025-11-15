#!/bin/bash

# Simple S3 Service API Examples
# Make sure the application is running on http://localhost:8080

BASE_URL="http://localhost:8080/api/s3"

echo "================================"
echo "Simple S3 Service API Examples"
echo "================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 1. Upload a file
echo -e "${BLUE}1. Upload a file${NC}"
echo "Creating a test file..."
echo "Hello, S3!" > test-file.txt

echo "Uploading test-file.txt..."
curl -X POST "${BASE_URL}/upload" \
  -F "file=@test-file.txt" \
  -F "key=my-test-file.txt"
echo -e "\n"

# 2. List all files
echo -e "${BLUE}2. List all files${NC}"
curl -X GET "${BASE_URL}/files"
echo -e "\n"

# 3. Check if file exists
echo -e "${BLUE}3. Check if file exists${NC}"
curl -X GET "${BASE_URL}/exists/my-test-file.txt"
echo -e "\n"

# 4. Download a file
echo -e "${BLUE}4. Download a file${NC}"
curl -X GET "${BASE_URL}/download/my-test-file.txt" \
  --output downloaded-file.txt
echo "File downloaded as 'downloaded-file.txt'"
echo -e "\n"

# 5. Generate presigned download URL
echo -e "${BLUE}5. Generate presigned download URL${NC}"
curl -X POST "${BASE_URL}/presigned/download" \
  -H "Content-Type: application/json" \
  -d '{
    "key": "my-test-file.txt",
    "expirationMinutes": 30
  }'
echo -e "\n"

# 6. Generate presigned upload URL
echo -e "${BLUE}6. Generate presigned upload URL${NC}"
PRESIGNED_RESPONSE=$(curl -s -X POST "${BASE_URL}/presigned/upload" \
  -H "Content-Type: application/json" \
  -d '{
    "key": "presigned-upload-test.txt",
    "contentType": "text/plain",
    "expirationMinutes": 60
  }')
echo "$PRESIGNED_RESPONSE"
echo -e "\n"

# Extract presigned URL and upload a file
PRESIGNED_URL=$(echo "$PRESIGNED_RESPONSE" | grep -o '"url":"[^"]*' | sed 's/"url":"//')

if [ ! -z "$PRESIGNED_URL" ]; then
  echo -e "${BLUE}7. Upload file using presigned URL${NC}"
  echo "Creating another test file..."
  echo "Uploaded via presigned URL!" > presigned-test.txt

  echo "Uploading using presigned URL..."
  curl -X PUT "$PRESIGNED_URL" \
    -H "Content-Type: text/plain" \
    --data-binary "@presigned-test.txt"
  echo -e "\n"
fi

# 8. List files again to see new uploads
echo -e "${BLUE}8. List all files (after uploads)${NC}"
curl -X GET "${BASE_URL}/files"
echo -e "\n"

# 9. Delete a file
echo -e "${BLUE}9. Delete a file${NC}"
curl -X DELETE "${BASE_URL}/delete/my-test-file.txt"
echo -e "\n"

# 10. Verify deletion
echo -e "${BLUE}10. Verify file was deleted${NC}"
curl -X GET "${BASE_URL}/exists/my-test-file.txt"
echo -e "\n"

# Cleanup
echo -e "${GREEN}Cleaning up test files...${NC}"
rm -f test-file.txt downloaded-file.txt presigned-test.txt

echo -e "${GREEN}Done!${NC}"
