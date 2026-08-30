# 현재 EC2 IP(13.125.210.6)를 직접 노출하던 구조를 ALB 뒤로 옮긴다.
# WAF는 ALB/CloudFront/API Gateway에만 붙일 수 있어 ALB가 선행 조건이다.
# HTTPS는 별도 도메인 검증(ACM 인증서)이 필요해 이번 범위에서는 제외 — HTTP 리스너만 생성한다.

resource "aws_security_group" "alb" {
  name        = "${var.name_prefix}-alb-sg"
  description = "ALB 인바운드(HTTP) 허용, EC2로는 app_port만 전달"
  vpc_id      = var.vpc_id

  ingress {
    description = "HTTP from internet"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.name_prefix}-alb-sg"
  }
}

resource "aws_lb" "backend" {
  name               = "${var.name_prefix}-alb"
  internal           = false
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb.id]
  subnets            = var.public_subnet_ids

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
    type             = "forward"
    target_group_arn = aws_lb_target_group.backend.arn
  }
}

# 반드시 확인/적용할 것: 기존 EC2 인스턴스의 보안 그룹에서
# app_port(기본 8080) 인바운드를 aws_security_group.alb.id 소스로만 허용하도록 변경해야 한다.
# 이 리포에는 기존 EC2의 보안 그룹 리소스가 없어(Terraform 관리 대상 아님) 여기서 직접 수정하지 않았다.
