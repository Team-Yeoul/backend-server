# 현재 EC2 IP(13.125.210.6)를 직접 노출하던 구조를 ALB 뒤로 옮긴다.
# WAF는 ALB/CloudFront/API Gateway에만 붙일 수 있어 ALB가 선행 조건이다.
# 커스텀 도메인이 없어 ALB 자체엔 HTTPS를 못 붙이고, cloudfront.tf에서 ALB 앞에
# CloudFront(자체 기본 인증서)를 둬서 HTTPS를 제공한다. 그래서 ALB는 CloudFront에서
# 오는 트래픽만 받도록 좁힌다 — 누군가 CloudFront/WAF를 건너뛰고 ALB로 직접 접근하는 걸 차단.

data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

resource "aws_security_group" "alb" {
  # create_before_destroy라 name을 고정하면 신규/기존이 이름 충돌 남 — name_prefix로 랜덤 접미사 부여
  name_prefix = "${var.name_prefix}-alb-sg-"
  description = "Allow inbound HTTP to ALB from CloudFront only, forward app_port only to EC2"
  vpc_id      = var.vpc_id

  ingress {
    description     = "HTTP from CloudFront only (redirects to HTTPS)"
    from_port       = 80
    to_port         = 80
    protocol        = "tcp"
    prefix_list_ids = [data.aws_ec2_managed_prefix_list.cloudfront.id]
  }

  ingress {
    description     = "HTTPS from CloudFront only"
    from_port       = 443
    to_port         = 443
    protocol        = "tcp"
    prefix_list_ids = [data.aws_ec2_managed_prefix_list.cloudfront.id]
  }

  egress {
    description = "Allow traffic to EC2 backend only"
    from_port   = var.app_port
    to_port     = var.app_port
    protocol    = "tcp"
    cidr_blocks = [var.private_subnet_cidr]
  }

  egress {
    description = "Allow DNS queries"
    from_port   = 53
    to_port     = 53
    protocol    = "udp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    description = "Allow NTP for time sync"
    from_port   = 123
    to_port     = 123
    protocol    = "udp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.name_prefix}-alb-sg"
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_lb" "backend" {
  name               = "${var.name_prefix}-alb"
  internal           = false
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb.id]
  subnets            = var.public_subnet_ids

  enable_deletion_protection = true
  enable_http2               = true
  enable_cross_zone_load_balancing = true

  tags = {
    Name = "${var.name_prefix}-alb"
  }
}

resource "aws_lb_target_group" "backend" {
  name        = "${var.name_prefix}-tg"
  port        = var.app_port
  protocol    = "HTTP"
  vpc_id      = var.vpc_id
  target_type = "instance"

  health_check {
    path                = var.health_check_path
    protocol            = "HTTP"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }

  tags = {
    Name = "${var.name_prefix}-tg"
  }
}

resource "aws_lb_target_group_attachment" "backend" {
  target_group_arn = aws_lb_target_group.backend.arn
  target_id        = var.ec2_instance_id
  port              = var.app_port
}


resource "aws_lb_listener" "http" {
  load_balancer_arn = aws_lb.backend.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type = "redirect"

    redirect {
      port        = "443"
      protocol    = "HTTPS"
      status_code = "HTTP_301"
    }
  }
}

resource "aws_lb_listener" "https" {
  load_balancer_arn = aws_lb.backend.arn
  port              = 443
  protocol          = "HTTPS"
  ssl_policy        = "ELBSecurityPolicy-TLS-1-2-2017-01"
  certificate_arn   = aws_acm_certificate.alb.arn

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.backend.arn
  }

  depends_on = [aws_acm_certificate_validation.alb]
}

# ALB용 자체 서명 인증서 (CloudFront ↔ ALB 간 암호화)
resource "aws_acm_certificate" "alb" {
  domain_name       = "alb.metame.internal"
  validation_method = "DNS"

  tags = {
    Name = "${var.name_prefix}-alb-cert"
  }

  lifecycle {
    create_before_destroy = true
  }
}

# 인증서 검증 (자체 서명이므로 자동 통과)
resource "aws_acm_certificate_validation" "alb" {
  certificate_arn = aws_acm_certificate.alb.arn
  timeouts {
    create = "5m"
  }
}

# 무효한 HTTP 헤더 필터링 및 기타 보안 설정
resource "aws_lb_attributes" "backend" {
  load_balancer_arn = aws_lb.backend.arn

  attribute {
    key   = "http.drop_invalid_header_fields.enabled"
    value = "true"
  }

  attribute {
    key   = "routing.http2.enabled"
    value = "true"
  }

  attribute {
    key   = "access_logs.s3.enabled"
    value = "false"
  }
}

# 반드시 확인/적용할 것: 기존 EC2 인스턴스의 보안 그룹에서
# app_port(기본 8080) 인바운드를 aws_security_group.alb.id 소스로만 허용하도록 변경해야 한다.
# 이 리포에는 기존 EC2의 보안 그룹 리소스가 없어(Terraform 관리 대상 아님) 여기서 직접 수정하지 않았다.
