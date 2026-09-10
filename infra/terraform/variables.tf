variable "aws_region" {
  description = "리전 (Supabase/기존 인프라와 동일하게 서울 리전 기준)"
  type        = string
  default     = "ap-northeast-2"
}

variable "name_prefix" {
  description = "리소스 이름 접두사"
  type        = string
  default     = "metame-backend"
}

variable "vpc_id" {
  description = "기존 EC2 인스턴스가 속한 VPC ID"
  type        = string
}

variable "public_subnet_ids" {
  description = "ALB를 배치할 퍼블릭 서브넷 ID 목록 (서로 다른 가용영역 최소 2개 필요)"
  type        = list(string)
}

variable "ec2_instance_id" {
  description = "현재 백엔드가 떠 있는 기존 EC2 인스턴스 ID (13.125.210.6에 매핑된 인스턴스)"
  type        = string
}

variable "app_port" {
  description = "컨테이너가 리스닝하는 포트 (Dockerfile의 EXPOSE와 동일)"
  type        = number
  default     = 8080
}

variable "health_check_path" {
  description = "ALB 타겟 그룹 헬스체크 경로 (Spring Boot Actuator, SecurityConfig에서 permitAll 처리됨)"
  type        = string
  default     = "/actuator/health"
}

variable "waf_rate_limit_per_5min" {
  description = "IP 하나당 5분 동안 허용할 최대 요청 수 (WAF rate-based rule)"
  type        = number
  default     = 2000
}

variable "private_subnet_cidr" {
  description = "EC2가 있는 프라이빗 서브넷의 CIDR (예: 172.31.32.0/20)"
  type        = string
}
