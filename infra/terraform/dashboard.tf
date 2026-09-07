# CloudWatch 콘솔에서 매번 네임스페이스/디멘션을 조합해 찾는 대신,
# 자주 보는 지표(ALB, WAF, CloudFront, EC2)와 최근 에러/차단 로그를 한 화면에 모아둔 대시보드.
# CloudFront 지표는 리전과 무관하게 항상 us-east-1에만 존재해서 위젯별로 region을 명시한다.

locals {
  alb_dimensions = {
    LoadBalancer = aws_lb.backend.arn_suffix
  }
  tg_dimensions = {
    LoadBalancer = aws_lb.backend.arn_suffix
    TargetGroup  = aws_lb_target_group.backend.arn_suffix
  }
  waf_dimensions = {
    WebACL = aws_wafv2_web_acl.backend.name
    Region = var.aws_region
    Rule   = "ALL"
  }
}

resource "aws_cloudwatch_dashboard" "backend" {
  dashboard_name = "${var.name_prefix}-overview"

  dashboard_body = jsonencode({
    widgets = [
      {
        type   = "metric"
        x      = 0
        y      = 0
        width  = 12
        height = 6
        properties = {
          title  = "ALB 요청 수 / 응답 시간"
          region = var.aws_region
          stat   = "Sum"
          period = 60
          metrics = [
            ["AWS/ApplicationELB", "RequestCount", "LoadBalancer", local.alb_dimensions.LoadBalancer, { stat = "Sum" }],
            ["AWS/ApplicationELB", "TargetResponseTime", "LoadBalancer", local.alb_dimensions.LoadBalancer, { stat = "Average", yAxis = "right" }]
          ]
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 0
        width  = 12
        height = 6
        properties = {
          title  = "ALB HTTP 상태코드 / 정상 타겟 수"
          region = var.aws_region
          period = 60
          metrics = [
            ["AWS/ApplicationELB", "HTTPCode_Target_2XX_Count", "LoadBalancer", local.alb_dimensions.LoadBalancer, { stat = "Sum" }],
            ["AWS/ApplicationELB", "HTTPCode_Target_4XX_Count", "LoadBalancer", local.alb_dimensions.LoadBalancer, { stat = "Sum" }],
            ["AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "LoadBalancer", local.alb_dimensions.LoadBalancer, { stat = "Sum" }],
            ["AWS/ApplicationELB", "HealthyHostCount", "LoadBalancer", local.alb_dimensions.LoadBalancer, "TargetGroup", local.tg_dimensions.TargetGroup, { stat = "Minimum", yAxis = "right" }]
          ]
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 6
        width  = 12
        height = 6
        properties = {
          title  = "WAF 허용 / 차단 요청 수"
          region = var.aws_region
          period = 60
          stat   = "Sum"
          metrics = [
            ["AWS/WAFV2", "AllowedRequests", "WebACL", local.waf_dimensions.WebACL, "Region", local.waf_dimensions.Region, "Rule", local.waf_dimensions.Rule],
            ["AWS/WAFV2", "BlockedRequests", "WebACL", local.waf_dimensions.WebACL, "Region", local.waf_dimensions.Region, "Rule", local.waf_dimensions.Rule]
          ]
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 6
        width  = 12
        height = 6
        properties = {
          title  = "CloudFront 요청 수 / 에러율 (항상 us-east-1)"
          region = "us-east-1"
          period = 60
          metrics = [
            ["AWS/CloudFront", "Requests", "DistributionId", aws_cloudfront_distribution.backend.id, { stat = "Sum" }],
            ["AWS/CloudFront", "4xxErrorRate", "DistributionId", aws_cloudfront_distribution.backend.id, { stat = "Average", yAxis = "right" }],
            ["AWS/CloudFront", "5xxErrorRate", "DistributionId", aws_cloudfront_distribution.backend.id, { stat = "Average", yAxis = "right" }]
          ]
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 12
        width  = 12
        height = 6
        properties = {
          title  = "EC2 CPU 사용률"
          region = var.aws_region
          period = 60
          stat   = "Average"
          metrics = [
            ["AWS/EC2", "CPUUtilization", "InstanceId", var.ec2_instance_id]
          ]
        }
      },
      {
        type   = "log"
        x      = 0
        y      = 18
        width  = 12
        height = 6
        properties = {
          title  = "최근 애플리케이션 에러 로그"
          region = var.aws_region
          view   = "table"
          query  = "SOURCE '${aws_cloudwatch_log_group.backend.name}' | fields @timestamp, level, message | filter level = \"ERROR\" | sort @timestamp desc | limit 20"
        }
      },
      {
        type   = "log"
        x      = 12
        y      = 18
        width  = 12
        height = 6
        properties = {
          title  = "최근 WAF 차단 요청"
          region = var.aws_region
          view   = "table"
          query  = "SOURCE '${aws_cloudwatch_log_group.waf.name}' | fields @timestamp, httpRequest.clientIp, terminatingRuleId, httpRequest.uri | filter action = \"BLOCK\" | sort @timestamp desc | limit 20"
        }
      }
    ]
  })
}

output "cloudwatch_dashboard_url" {
  value = "https://${var.aws_region}.console.aws.amazon.com/cloudwatch/home?region=${var.aws_region}#dashboards:name=${aws_cloudwatch_dashboard.backend.dashboard_name}"
}
