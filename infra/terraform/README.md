# infra/terraform

`13.125.210.6` EC2 인스턴스 앞에 ALB를 새로 만들고, 그 ALB에 WAF(WebACL)를 붙이는 Terraform입니다. WAF는 ALB/CloudFront/API Gateway에만 붙일 수 있어서 ALB가 선행 조건입니다.

## 포함된 것

- `aws_lb` (ALB, HTTP:80 리스너만 — HTTPS는 별도 도메인/ACM 인증서 준비 후 추가)
- `aws_lb_target_group` + `aws_lb_target_group_attachment` (기존 EC2 인스턴스를 타겟으로 등록, 헬스체크는 `/actuator/health`)
- `aws_wafv2_web_acl` (AWS 관리형 규칙 2종 + IP당 5분 요청 수 제한) + ALB 연결

## 포함되지 않은 것 / 직접 하셔야 하는 것

1. **기존 EC2 인스턴스의 보안 그룹 수정** — `app_port`(기본 8080) 인바운드를 이 Terraform이 만드는 ALB 보안 그룹(`aws_security_group.alb`)에서만 오도록 좁혀야 합니다. 기존 EC2가 이 저장소의 Terraform 상태로 관리되지 않아서 여기서 직접 건드리지 않았습니다.
2. **DNS/클라이언트 쪽 주소 변경** — 적용 후 `terraform output alb_dns_name`으로 나오는 ALB 주소로 클라이언트/도메인을 바꿔야 합니다. `13.125.210.6`을 직접 호출하는 기존 클라이언트는 ALB가 붙어도 자동으로 바뀌지 않습니다.
3. **HTTPS** — 이번 범위에서는 HTTP 리스너만 만들었습니다. 도메인이 정해지면 ACM 인증서 발급 후 443 리스너를 추가해야 합니다.

## 사용법

```bash
cd infra/terraform
cp terraform.tfvars.example terraform.tfvars
# terraform.tfvars를 실제 vpc_id / public_subnet_ids / ec2_instance_id로 채운다

terraform init
terraform plan   # 반드시 먼저 확인
terraform apply
```

`terraform.tfvars`와 상태 파일(`*.tfstate`)은 계정별 리소스 ID와 민감 정보를 담을 수 있어 `.gitignore`에 이미 추가되어 있습니다.
