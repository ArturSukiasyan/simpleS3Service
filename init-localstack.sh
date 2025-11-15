#!/bin/bash

echo "Initializing LocalStack S3..."

# Wait for LocalStack to be ready
sleep 5

# Create the test bucket
awslocal s3 mb s3://test-bucket

# List buckets to verify
awslocal s3 ls

echo "LocalStack initialization complete!"
