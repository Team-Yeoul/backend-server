# infra/deploy

`i-0c10e53c0978a9902` EC2 인스턴스의 `/opt/metame/deploy.sh` 사본입니다. **실제로 실행되는 파일은 EC2 위에 있는 파일이고, 여기 있는 건 버전관리/백업용 사본입니다.** 이 리포 파일을 고친다고 배포 동작이 자동으로 바뀌지 않습니다.

## 역할

GitHub Actions(다른 리포에 있음, 이 리포 안이 아님)가 이미지를 빌드해서 ECR에 push한 뒤, SSM Run Command로 EC2에서 이 스크립트를 실행시킵니다:

```
/opt/metame/deploy.sh <git commit SHA>
```

동작 순서:
1. Secrets Manager(`yeoul/metame/backend/prod`)에서 환경변수를 가져와 `/opt/metame/.env`를 새로 생성
2. ECR에서 해당 태그의 이미지를 pull
3. 기존 컨테이너를 백업 이름으로 바꾸고 새 컨테이너 시작
4. `/actuator/health`로 헬스체크, 실패하면 자동으로 이전 컨테이너로 롤백

## 스크립트를 수정하고 싶을 때

1. 이 파일(`infra/deploy/deploy.sh`)을 먼저 고치고 커밋
2. SSM Run Command(`AWS-RunShellScript`)로 EC2에 실제 반영:
   ```bash
   SCRIPT_B64=$(base64 -i infra/deploy/deploy.sh | tr -d '\n')
   aws ssm send-command \
     --instance-ids i-0c10e53c0978a9902 \
     --document-name "AWS-RunShellScript" \
     --parameters "commands=[\"cp /opt/metame/deploy.sh /opt/metame/deploy.sh.bak\", \"echo $SCRIPT_B64 | base64 -d > /opt/metame/deploy.sh\", \"chmod +x /opt/metame/deploy.sh\"]"
   ```
3. 반영 후 실제로 한 번 배포를 돌려서 정상 동작하는지 확인

백업은 `/opt/metame/deploy.sh.bak`에 있습니다(직전 버전 하나만).

## 환경변수 (Secrets Manager: `yeoul/metame/backend/prod`)

값은 AWS 콘솔의 Secrets Manager에서만 관리합니다(이 리포에 저장하지 않음). 현재 키 목록:

- `AI_PROVIDER`, `CLAUDE_API_KEY`, `CLAUDE_MODEL`, `OPENAI_API_KEY`, `OPENAI_MODEL`
- `JWT_SECRET`
- `MAIL_USERNAME`, `MAIL_PASSWORD`
- `METAME_ALLOWED_ORIGIN_PATTERNS` — CORS 허용 origin 목록(쉼표 구분)
- `METAME_DB_URL`, `METAME_DB_USERNAME`, `METAME_DB_PASSWORD`
- `METAME_REDIS_URL`

새 환경변수가 필요해지면 Secrets Manager의 JSON에 키를 추가하기만 하면 됩니다 — `deploy.sh`가 매번 전체 키를 `.env`로 그대로 풀어서 씁니다.
