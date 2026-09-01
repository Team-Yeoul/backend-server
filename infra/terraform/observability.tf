# EC2 컨테이너 로그를 CloudWatch Logs로 보내기 위한 로그 그룹 + IAM 권한.
# 실제 로그 드라이버 설정(docker run --log-driver=awslogs)은 infra/deploy/deploy.sh에서 함.
# metame-ec2-role은 이 리포가 만든 리소스가 아니라(기존 EC2 인스턴스에 이미 붙어있던 역할),
# 새로 만들지 않고 기존 role에 인라인 정책만 추가한다.

resource "aws_cloudwatch_log_group" "backend" {
  name              = "/metame-backend/app"
  retention_in_days = 30

  tags = {
    Name = "${var.name_prefix}-app-logs"
  }
}

data "aws_iam_role" "ec2" {
  name = "metame-ec2-role"
}

resource "aws_iam_role_policy" "ec2_cloudwatch_logs" {
  name = "MetameCloudWatchLogsPolicy"
  role = data.aws_iam_role.ec2.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "WriteAppLogs"
        Effect = "Allow"
        Action = [
          "logs:CreateLogStream",
          "logs:PutLogEvents",
          "logs:DescribeLogStreams"
        ]
        Resource = [
          "${aws_cloudwatch_log_group.backend.arn}:*"
        ]
      }
    ]
  })
}

output "cloudwatch_log_group_name" {
  value = aws_cloudwatch_log_group.backend.name
}
