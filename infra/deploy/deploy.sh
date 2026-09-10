#!/usr/bin/env bash
set -Eeuo pipefail

AWS_REGION="${AWS_REGION:-ap-northeast-2}"
AWS_ACCOUNT_ID="${AWS_ACCOUNT_ID:-$(aws sts get-caller-identity --query Account --output text)}"
ECR_REPOSITORY="${ECR_REPOSITORY:-yeoul/metame-backend}"
SECRET_NAME_PREFIX="${SECRET_NAME_PREFIX:-yeoul/metame}"
ENVIRONMENT="${ENVIRONMENT:-prod}"
SECRET_ID="${SECRET_NAME_PREFIX}/backend/${ENVIRONMENT}"

IMAGE_TAG="${1:?배포할 이미지 태그를 입력해야 합니다.}"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"
IMAGE_URI="${ECR_REGISTRY}/${ECR_REPOSITORY}:${IMAGE_TAG}"

ENV_FILE="/opt/metame/.env"
CONTAINER_NAME="metame-backend"
PREVIOUS_CONTAINER="metame-backend-previous"
HEALTH_URL="http://127.0.0.1:8080/actuator/health"
LOG_GROUP="/metame-backend/app"
LOG_STREAM="metame-backend"

echo "배포 시작: ${IMAGE_URI}"

echo "Secrets Manager(${SECRET_ID})에서 환경변수 가져오는 중"
aws secretsmanager get-secret-value --region "${AWS_REGION}" --secret-id "${SECRET_ID}" \
  --query 'SecretString' --output text \
  | jq -r 'to_entries | map("\(.key)=\(.value)") | .[]' > "${ENV_FILE}.tmp"

if [[ ! -s "${ENV_FILE}.tmp" ]]; then
  echo "Secrets Manager에서 환경변수를 가져오지 못했습니다 (빈 결과)." >&2
  rm -f "${ENV_FILE}.tmp"
  exit 1
fi

mv "${ENV_FILE}.tmp" "${ENV_FILE}"
chmod 600 "${ENV_FILE}"
echo "환경변수 파일 갱신 완료: ${ENV_FILE}"

echo "ECR 로그인"
aws ecr get-login-password --region "${AWS_REGION}" | docker login --username AWS --password-stdin "${ECR_REGISTRY}"

echo "새 이미지 Pull"
docker pull "${IMAGE_URI}"

echo "과거 백업 컨테이너 정리"
docker rm -f "${PREVIOUS_CONTAINER}" >/dev/null 2>&1 || true

if docker container inspect "${CONTAINER_NAME}" >/dev/null 2>&1; then
  echo "기존 컨테이너 중지"
  docker stop "${CONTAINER_NAME}"

  echo "기존 컨테이너를 백업 이름으로 변경"
  docker rename "${CONTAINER_NAME}" "${PREVIOUS_CONTAINER}"
fi

echo "새 컨테이너 시작 (로그는 CloudWatch Logs ${LOG_GROUP}/${LOG_STREAM}로 전송됨)"
docker run -d --name "${CONTAINER_NAME}" --restart unless-stopped --env-file "${ENV_FILE}" \
  --log-driver=awslogs \
  --log-opt awslogs-region="${AWS_REGION}" \
  --log-opt awslogs-group="${LOG_GROUP}" \
  --log-opt awslogs-stream="${LOG_STREAM}" \
  -p 127.0.0.1:8080:8080 "${IMAGE_URI}"

echo "애플리케이션 헬스체크 대기"

DEPLOY_SUCCESS=false

for attempt in $(seq 1 60); do
  if curl -fsS "${HEALTH_URL}" 2>/dev/null | grep -q '"status":"UP"'; then
    DEPLOY_SUCCESS=true
    break
  fi

  echo "헬스체크 대기 중: ${attempt}/60"
  sleep 5
done

if [[ "${DEPLOY_SUCCESS}" != "true" ]]; then
  echo "새 버전 헬스체크 실패" >&2

  echo "새 컨테이너 로그 (awslogs 드라이버라 docker logs로는 안 보일 수 있음 — CloudWatch Logs ${LOG_GROUP}/${LOG_STREAM} 확인):"
  docker logs --tail 200 "${CONTAINER_NAME}" || true

  echo "실패한 새 컨테이너 제거"
  docker rm -f "${CONTAINER_NAME}" || true

  if docker container inspect "${PREVIOUS_CONTAINER}" >/dev/null 2>&1; then
    echo "이전 버전으로 롤백"
    docker rename "${PREVIOUS_CONTAINER}" "${CONTAINER_NAME}"
    docker start "${CONTAINER_NAME}"

    echo "롤백 헬스체크"
    for attempt in $(seq 1 60); do
      if curl -fsS "${HEALTH_URL}" 2>/dev/null | grep -q '"status":"UP"'; then
        echo "이전 버전 롤백 성공"
        break
      fi
      sleep 5
    done
  fi

  exit 1
fi

echo "새 버전 헬스체크 성공"

docker rm -f "${PREVIOUS_CONTAINER}" >/dev/null 2>&1 || true
docker image prune -f

echo "배포 완료: ${IMAGE_URI}"

