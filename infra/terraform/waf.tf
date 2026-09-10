resource "aws_wafv2_web_acl" "backend" {
  name        = "${var.name_prefix}-waf"
  description = "WebACL protecting the MetaMe backend ALB"
  scope       = "REGIONAL" # ALB에 붙이는 WAF는 REGIONAL, CloudFront는 CLOUDFRONT

  default_action {
    allow {}
  }

  # AWS 관리형 규칙 — SQL 인젝션, XSS 등 일반적인 웹 공격 패턴 차단
  rule {
    name     = "AWS-AWSManagedRulesCommonRuleSet"
    priority = 1

    override_action {
      none {}
    }

    statement {
      managed_rule_group_statement {
        name        = "AWSManagedRulesCommonRuleSet"
        vendor_name = "AWS"
      }
    }

    visibility_config {
      cloudwatch_metrics_enabled = true
      metric_name                = "${var.name_prefix}-common-rule-set"
      sampled_requests_enabled   = true
    }
  }

  # AWS 관리형 규칙 — 알려진 악성 입력 패턴(로그4j 등 익스플로잇 페이로드) 차단
  rule {
    name     = "AWS-AWSManagedRulesKnownBadInputsRuleSet"
    priority = 2

    override_action {
      none {}
    }

    statement {
      managed_rule_group_statement {
        name        = "AWSManagedRulesKnownBadInputsRuleSet"
        vendor_name = "AWS"
      }
    }

    visibility_config {
      cloudwatch_metrics_enabled = true
      metric_name                = "${var.name_prefix}-known-bad-inputs"
      sampled_requests_enabled   = true
    }
  }

  # IP당 5분 요청 수 제한 — 애플리케이션 레벨 로그인/OTP 잠금(Redis)과 별개로 엣지에서 대량 요청 자체를 차단
  rule {
    name     = "RateLimitPerIp"
    priority = 3

    action {
      block {}
    }

    statement {
      rate_based_statement {
        limit              = var.waf_rate_limit_per_5min
        aggregate_key_type = "IP"
      }
    }

    visibility_config {
      cloudwatch_metrics_enabled = true
      metric_name                = "${var.name_prefix}-rate-limit"
      sampled_requests_enabled   = true
    }
  }

  visibility_config {
    cloudwatch_metrics_enabled = true
    metric_name                = "${var.name_prefix}-waf"
    sampled_requests_enabled   = true
  }

  tags = {
    Name = "${var.name_prefix}-waf"
  }
}

resource "aws_wafv2_web_acl_association" "backend" {
  resource_arn = aws_lb.backend.arn
  web_acl_arn  = aws_wafv2_web_acl.backend.arn
}

# CloudWatch 메트릭(집계 카운트)과는 별개로, 개별 요청 단위 상세 로그(어떤 규칙에 왜 걸렸는지 등)를
# 보려면 WAF 로깅을 별도로 켜야 한다. 로그 그룹 이름은 AWS 요구사항상 "aws-waf-logs-"로 시작해야 함.
data "aws_caller_identity" "current" {}

resource "aws_cloudwatch_log_group" "waf" {
  name              = "aws-waf-logs-${var.name_prefix}"
  retention_in_days = 30

  tags = {
    Name = "${var.name_prefix}-waf-logs"
  }
}

resource "aws_cloudwatch_log_resource_policy" "waf" {
  policy_name = "${var.name_prefix}-waf-logs-policy"

  policy_document = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "AWSWAFLogging"
        Effect = "Allow"
        Principal = {
          Service = "delivery.logs.amazonaws.com"
        }
        Action   = ["logs:CreateLogStream", "logs:PutLogEvents"]
        Resource = "${aws_cloudwatch_log_group.waf.arn}:*"
        Condition = {
          StringEquals = {
            "aws:SourceAccount" = data.aws_caller_identity.current.account_id
          }
          ArnLike = {
            "aws:SourceArn" = aws_wafv2_web_acl.backend.arn
          }
        }
      }
    ]
  })
}

resource "aws_wafv2_web_acl_logging_configuration" "backend" {
  resource_arn            = aws_wafv2_web_acl.backend.arn
  log_destination_configs = [aws_cloudwatch_log_group.waf.arn]

  redacted_fields {
    single_header {
      name = "authorization"
    }
  }

  redacted_fields {
    single_header {
      name = "cookie"
    }
  }

  depends_on = [aws_cloudwatch_log_resource_policy.waf]
}

output "waf_log_group_name" {
  value = aws_cloudwatch_log_group.waf.name
}
