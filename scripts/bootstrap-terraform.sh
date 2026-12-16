#!/usr/bin/env bash
set -euo pipefail

AWS_REGION="${AWS_REGION:-us-east-1}"
ENVIRONMENT="${ENVIRONMENT:-dev}"
PROJECT_NAME="${PROJECT_NAME:-fintrack}"
AWS_ACCOUNT_ID="${AWS_ACCOUNT_ID:-$(aws sts get-caller-identity --query Account --output text)}"
STATE_BUCKET="${PROJECT_NAME}-terraform-state-${AWS_ACCOUNT_ID}-${AWS_REGION}"
BACKEND_CONFIG_FILE="${BACKEND_CONFIG_FILE:-deployment/terraform/backend.hcl}"
JWT_SECRET_NAME="${PROJECT_NAME}/${ENVIRONMENT}/jwt-signing-key"

echo "Bootstrapping Terraform state bucket: ${STATE_BUCKET} in ${AWS_REGION}"

if ! aws s3api head-bucket --bucket "${STATE_BUCKET}" 2>/dev/null; then
  if [ "${AWS_REGION}" = "us-east-1" ]; then
    aws s3api create-bucket --bucket "${STATE_BUCKET}" --region "${AWS_REGION}"
  else
    aws s3api create-bucket --bucket "${STATE_BUCKET}" --region "${AWS_REGION}" \
      --create-bucket-configuration LocationConstraint="${AWS_REGION}"
  fi
fi

aws s3api put-bucket-versioning --bucket "${STATE_BUCKET}" \
  --versioning-configuration Status=Enabled

aws s3api put-bucket-encryption --bucket "${STATE_BUCKET}" \
  --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}'

aws s3api put-public-access-block --bucket "${STATE_BUCKET}" \
  --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true

cat > "${BACKEND_CONFIG_FILE}" <<EOF
bucket              = "${STATE_BUCKET}"
key                 = "${PROJECT_NAME}/${ENVIRONMENT}/terraform.tfstate"
region              = "${AWS_REGION}"
encrypt             = true
use_lockfile        = true
allowed_account_ids = ["${AWS_ACCOUNT_ID}"]
EOF

echo "Wrote backend configuration to ${BACKEND_CONFIG_FILE} (do not commit environment-specific secrets)."

JWT_SECRET_VALUE="$(openssl rand -base64 48 | tr -d '\n')"
if aws secretsmanager describe-secret --secret-id "${JWT_SECRET_NAME}" --region "${AWS_REGION}" >/dev/null 2>&1; then
  echo "Secrets Manager secret ${JWT_SECRET_NAME} already exists; leaving existing value untouched."
else
  aws secretsmanager create-secret \
    --name "${JWT_SECRET_NAME}" \
    --region "${AWS_REGION}" \
    --secret-string "${JWT_SECRET_VALUE}" >/dev/null
  echo "Created Secrets Manager secret ${JWT_SECRET_NAME} with a generated 48-byte key."
fi
